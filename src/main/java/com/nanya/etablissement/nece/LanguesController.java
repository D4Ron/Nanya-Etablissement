package com.nanya.etablissement.nece;

import com.nanya.etablissement.academics.TeacherScope;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.learning.LearningAccess;
import com.nanya.etablissement.learning.LearningRepos;
import com.nanya.etablissement.learning.Product;
import com.nanya.etablissement.learning.ProgressEvent;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static com.nanya.etablissement.core.common.Lookup.get;

/**
 * Nanya Langues: languages (local ones included), vocabulary with reference audio, and the
 * learner's pronunciation recordings, scored automatically when a scorer is configured or
 * reviewed by a tutor. Level tests are quizzes of type LEVEL_TEST (certifying).
 */
@Tag(name = "NECE — Nanya Langues")
@RestController
@RequestMapping("/api/langues")
@RequiredArgsConstructor
@Transactional
public class LanguesController {

    static final long MAX_AUDIO_BYTES = 5L * 1024 * 1024;

    private final NeceRepos.Languages languages;
    private final NeceRepos.Vocabulary vocabulary;
    private final NeceRepos.Recordings recordings;
    private final LearningRepos.Events events;
    private final LearningAccess access;
    private final List<PronunciationScorer> scorers;
    @Value("${nanya.storage.dir:data/uploads}")
    private String storageDir;

    public record LanguageView(String code, String name, String nativeName, boolean local, String countryCode) {
    }

    public record WordView(UUID id, String term, String translation, String example, String audioUrl, String theme) {
    }

    public record RecordingView(UUID id, String languageCode, UUID vocabularyItemId, Instant at, Double score, String feedback, long sizeBytes) {
        static RecordingView of(Recording r) {
            return new RecordingView(r.getId(), r.getLanguageCode(), r.getVocabularyItemId(), r.getCreatedAt(), r.getScore(), r.getFeedback(),
                    r.getSizeBytes());
        }
    }

    @GetMapping("/languages")
    public List<LanguageView> languages() {
        return languages.findAllByOrderByLocalDescNameAsc().stream()
                .map(l -> new LanguageView(l.getCode(), l.getName(), l.getNativeName(), l.isLocal(), l.getCountryCode())).toList();
    }

    @GetMapping("/languages/{code}/vocabulary")
    public List<WordView> vocabulary(@PathVariable String code) {
        return vocabulary.findByLanguageCodeOrderByThemeAscTermAsc(code).stream()
                .map(v -> new WordView(v.getId(), v.getTerm(), v.getTranslation(), v.getExample(), v.getAudioUrl(), v.getTheme())).toList();
    }

    @Operation(summary = "Envoyer un enregistrement de prononciation (audio, 5 Mo max)")
    @PostMapping(value = "/recordings", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RecordingView record(@RequestParam("file") MultipartFile file, @RequestParam String languageCode,
                                @RequestParam(required = false) UUID vocabularyItemId) throws IOException {
        UUID me = AuthenticatedAccount.require().id();
        access.require(access.canOpenProduct(me, Product.LANGUES));
        String type = Objects.toString(file.getContentType(), "");
        if (file.isEmpty() || !type.startsWith("audio/")) {
            throw new BadRequestException("Envoyez un fichier audio.");
        }
        if (file.getSize() > MAX_AUDIO_BYTES) {
            throw new BadRequestException("Enregistrement trop long (5 Mo maximum).");
        }
        VocabularyItem word = vocabularyItemId == null ? null : get(vocabulary, vocabularyItemId, "Mot");
        Path dir = Path.of(storageDir, "recordings", me.toString());
        Files.createDirectories(dir);
        Path target = dir.resolve(UUID.randomUUID() + extension(type));
        byte[] bytes = file.getBytes();
        Files.write(target, bytes);
        Recording r = new Recording();
        r.setAccountId(me);
        r.setLanguageCode(languageCode);
        r.setVocabularyItemId(word == null ? null : word.getId());
        r.setStoragePath(target.toString());
        r.setContentType(type);
        r.setSizeBytes(bytes.length);
        for (PronunciationScorer s : scorers) {
            var score = s.score(bytes, type, languageCode, word == null ? null : word.getTerm());
            if (score.isPresent()) {
                r.setScore(score.get().percent());
                r.setFeedback(score.get().feedback());
                break;
            }
        }
        recordings.save(r);
        ProgressEvent e = new ProgressEvent();
        e.setAccountId(me);
        e.setProduct(Product.LANGUES);
        e.setKind("RECORDING");
        e.setRefId(r.getId());
        e.setLabel("Prononciation : " + (word == null ? languageCode : word.getTerm()));
        e.setScorePercent(r.getScore());
        events.save(e);
        return RecordingView.of(r);
    }

    @GetMapping("/recordings")
    public List<RecordingView> mine() {
        return recordings.findByAccountIdOrderByCreatedAtDesc(AuthenticatedAccount.require().id()).stream().map(RecordingView::of).toList();
    }

    @GetMapping("/recordings/{id}/audio")
    public ResponseEntity<byte[]> audio(@PathVariable UUID id) throws IOException {
        Recording r = get(recordings, id, "Enregistrement");
        UUID me = AuthenticatedAccount.require().id();
        if (!r.getAccountId().equals(me) && !reviewer()) {
            throw new ForbiddenException("Cet enregistrement n'est pas le vôtre.");
        }
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(r.getContentType())).body(Files.readAllBytes(Path.of(r.getStoragePath())));
    }

    @Operation(summary = "Tuteurs : enregistrements à évaluer")
    @GetMapping("/review")
    public List<RecordingView> toReview() {
        requireReviewer();
        return recordings.findByScoreIsNullAndFeedbackIsNullOrderByCreatedAt().stream().map(RecordingView::of).toList();
    }

    @PostMapping("/review/{id}")
    public RecordingView review(@PathVariable UUID id, @RequestParam double score, @RequestParam(required = false) String feedback) {
        requireReviewer();
        if (score < 0 || score > 100) {
            throw new BadRequestException("Note sur 100.");
        }
        Recording r = get(recordings, id, "Enregistrement");
        r.setScore(score);
        r.setFeedback(feedback);
        r.setReviewedBy(AuthenticatedAccount.require().id());
        return RecordingView.of(r);
    }

    private static boolean reviewer() {
        return TeacherScope.can("ROLE_CONTENT_EDITOR") || TeacherScope.can("ROLE_SUPER_ADMIN");
    }

    private static void requireReviewer() {
        if (!reviewer()) {
            throw new ForbiddenException("Réservé aux tuteurs Nanya Langues.");
        }
    }

    private static String extension(String type) {
        return switch (type) {
            case "audio/mpeg" -> ".mp3";
            case "audio/ogg" -> ".ogg";
            case "audio/wav", "audio/x-wav" -> ".wav";
            case "audio/mp4", "audio/aac" -> ".m4a";
            default -> ".webm";
        };
    }
}
