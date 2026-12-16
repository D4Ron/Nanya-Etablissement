package com.nanya.etablissement.tutor;

import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.learning.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.nanya.etablissement.core.common.Lookup.get;

/** The AI tutor: conversations kept per learner, optionally anchored to a lesson or an exercise. */
@Slf4j
@Tag(name = "NECE — tuteur IA")
@RestController
@RequestMapping("/api/tutor")
@RequiredArgsConstructor
@Transactional
public class TutorService {

    public interface Conversations extends JpaRepository<TutorConversation, UUID> {
        List<TutorConversation> findByAccountIdOrderByUpdatedAtDesc(UUID accountId);
    }

    /** Messages a learner may send per conversation, to keep costs bounded. */
    static final int MAX_LEARNER_MESSAGES = 60;

    private final Conversations conversations;
    private final LearningRepos.Lessons lessons;
    private final LearningRepos.Exercises exercises;
    private final LearningAccess access;
    private final List<TutorClient> clients;

    public record StartRequest(Product product, UUID lessonId, UUID exerciseId, String title) {
    }

    public record SendRequest(@NotBlank @Size(max = 4000) String text) {
    }

    public record MessageView(String role, String content, Instant at) {
    }

    public record ConversationView(UUID id, Product product, String title, boolean aiAvailable, List<MessageView> messages) {
    }

    @GetMapping("/conversations")
    public List<ConversationView> mine() {
        return conversations.findByAccountIdOrderByUpdatedAtDesc(AuthenticatedAccount.require().id()).stream()
                .map(c -> new ConversationView(c.getId(), c.getProduct(), c.getTitle(), ai() != null, List.of())).toList();
    }

    @PostMapping("/conversations")
    public ConversationView start(@RequestBody StartRequest r) {
        UUID me = AuthenticatedAccount.require().id();
        TutorConversation c = new TutorConversation();
        c.setAccountId(me);
        c.setProduct(r.product() == null ? Product.SCHOOL : r.product());
        if (r.exerciseId() != null) {
            Exercise e = get(exercises, r.exerciseId(), "Exercice");
            access.require(access.canOpen(me, e.getLesson().getCourse()));
            c.setExerciseId(e.getId());
            c.setLessonId(e.getLesson().getId());
            c.setProduct(e.getLesson().getCourse().getProduct());
            c.setTitle("Exercice : " + e.getTitle());
        } else if (r.lessonId() != null) {
            Lesson l = get(lessons, r.lessonId(), "Leçon");
            access.require(access.canOpen(me, l.getCourse()));
            c.setLessonId(l.getId());
            c.setProduct(l.getCourse().getProduct());
            c.setTitle("Leçon : " + l.getTitle());
        }
        if (r.title() != null && !r.title().isBlank()) {
            c.setTitle(r.title());
        }
        if (c.getTitle() == null) {
            c.setTitle("Question libre");
        }
        return view(conversations.save(c));
    }

    @GetMapping("/conversations/{id}")
    public ConversationView open(@PathVariable UUID id) {
        return view(own(id));
    }

    @Operation(summary = "Envoyer un message au tuteur et recevoir sa réponse")
    @PostMapping("/conversations/{id}/messages")
    public ConversationView send(@PathVariable UUID id, @Valid @RequestBody SendRequest r) {
        TutorConversation c = own(id);
        long sent = c.getMessages().stream().filter(m -> m.getRole().equals("USER")).count();
        if (sent >= MAX_LEARNER_MESSAGES) {
            throw new BadRequestException("Cette conversation est terminée. Commencez-en une nouvelle.");
        }
        add(c, "USER", r.text().trim());
        TutorClient ai = ai();
        String answer;
        if (ai == null) {
            answer = "Le tuteur IA n'est pas encore activé sur cette plateforme. Demande à ton enseignant, ou relis l'indice de l'exercice.";
        } else {
            try {
                answer = ai.reply(TutorPrompts.system(context(c)), c.getMessages().stream()
                        .map(m -> new TutorClient.Turn(m.getRole().equals("USER"), m.getContent())).toList());
            } catch (RuntimeException e) {
                log.warn("Tutor call failed: {}", e.toString());
                answer = "Le tuteur est momentanément indisponible. Réessaie dans un instant.";
            }
        }
        add(c, "ASSISTANT", answer.isBlank() ? "…" : answer);
        c.setUpdatedAt(Instant.now());
        return view(c);
    }

    private TutorPrompts.Context context(TutorConversation c) {
        String first = AuthenticatedAccount.current().map(a -> a.name().split(" ")[0]).orElse(null);
        Lesson l = c.getLessonId() == null ? null : lessons.findById(c.getLessonId()).orElse(null);
        Exercise e = c.getExerciseId() == null ? null : exercises.findById(c.getExerciseId()).orElse(null);
        Course course = l == null ? null : l.getCourse();
        return new TutorPrompts.Context(c.getProduct(), first,
                course == null || course.getLevel() == null ? null : course.getLevel().getName(),
                course == null || course.getSubject() == null ? null : course.getSubject().getName(),
                l == null ? null : l.getTitle(), l == null ? null : l.getContent(),
                e == null ? null : e.getStatement(), e == null ? null : e.getHint());
    }

    private void add(TutorConversation c, String role, String text) {
        TutorMessage m = new TutorMessage();
        m.setConversation(c);
        m.setRole(role);
        m.setContent(text);
        c.getMessages().add(m);
        conversations.saveAndFlush(c);
    }

    private TutorClient ai() {
        return clients.stream().filter(TutorClient::available).findFirst().orElse(null);
    }

    private TutorConversation own(UUID id) {
        TutorConversation c = get(conversations, id, "Conversation");
        if (!c.getAccountId().equals(AuthenticatedAccount.require().id())) {
            throw new ForbiddenException("Cette conversation n'est pas la vôtre.");
        }
        return c;
    }

    private ConversationView view(TutorConversation c) {
        return new ConversationView(c.getId(), c.getProduct(), c.getTitle(), ai() != null,
                c.getMessages().stream().map(m -> new MessageView(m.getRole(), m.getContent(), m.getCreatedAt())).toList());
    }
}
