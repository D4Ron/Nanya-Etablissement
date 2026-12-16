package com.nanya.etablissement.support;

import com.nanya.etablissement.academics.TeacherScope;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.notify.Inbox;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.ForbiddenException;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.nanya.etablissement.core.common.Lookup.get;

/** Support tickets: anyone signed in opens one; the NECE support team (platform role SUPPORT) answers. */
@Tag(name = "Support")
@RestController
@RequestMapping("/api/support")
@RequiredArgsConstructor
@Transactional
public class SupportController {

    public interface Tickets extends JpaRepository<Ticket, UUID> {
        List<Ticket> findByAccountIdOrderByUpdatedAtDesc(UUID accountId);

        List<Ticket> findByStatusOrderByUpdatedAtAsc(String status);
    }

    private static final SecureRandom RANDOM = new SecureRandom();

    private final Tickets tickets;
    private final Inbox inbox;

    public record NewTicket(@NotBlank String subject, String category, UUID establishmentId, @NotBlank @Size(max = 8000) String body) {
    }

    public record Reply(@NotBlank @Size(max = 8000) String body) {
    }

    public record MessageView(boolean fromSupport, String body, Instant at) {
    }

    public record TicketView(UUID id, String number, String subject, String category, String status, Instant updatedAt, List<MessageView> messages) {
        static TicketView of(Ticket t, boolean full) {
            return new TicketView(t.getId(), t.getNumber(), t.getSubject(), t.getCategory(), t.getStatus(), t.getUpdatedAt(),
                    full ? t.getMessages().stream().map(m -> new MessageView(m.isFromSupport(), m.getBody(), m.getCreatedAt())).toList() : List.of());
        }
    }

    @PostMapping("/tickets")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketView open(@Valid @RequestBody NewTicket r) {
        Ticket t = new Ticket();
        t.setNumber("SUP-" + (100000 + RANDOM.nextInt(900000)));
        t.setAccountId(AuthenticatedAccount.require().id());
        t.setEstablishmentId(r.establishmentId());
        t.setSubject(r.subject());
        t.setCategory(r.category() == null ? "OTHER" : r.category());
        add(t, r.body(), false);
        return TicketView.of(tickets.save(t), true);
    }

    @GetMapping("/tickets")
    public List<TicketView> mine() {
        return tickets.findByAccountIdOrderByUpdatedAtDesc(AuthenticatedAccount.require().id()).stream().map(t -> TicketView.of(t, false)).toList();
    }

    @GetMapping("/tickets/{id}")
    public TicketView ticket(@PathVariable UUID id) {
        return TicketView.of(visible(id), true);
    }

    @PostMapping("/tickets/{id}/messages")
    public TicketView reply(@PathVariable UUID id, @Valid @RequestBody Reply r) {
        Ticket t = visible(id);
        if ("CLOSED".equals(t.getStatus())) {
            throw new BadRequestException("Cette demande est close. Ouvrez-en une nouvelle.");
        }
        boolean staff = support() && !t.getAccountId().equals(AuthenticatedAccount.require().id());
        add(t, r.body(), staff);
        t.setStatus(staff ? "ANSWERED" : "OPEN");
        if (staff) {
            inbox.send(t.getAccountId(), "SUPPORT", "Réponse à votre demande " + t.getNumber(), t.getSubject(), "/support/" + t.getId());
        }
        t.setUpdatedAt(Instant.now());
        return TicketView.of(t, true);
    }

    @PostMapping("/tickets/{id}/close")
    public TicketView close(@PathVariable UUID id) {
        Ticket t = visible(id);
        t.setStatus("CLOSED");
        return TicketView.of(t, false);
    }

    @GetMapping("/queue")
    public List<TicketView> queue() {
        if (!support()) {
            throw new ForbiddenException("Réservé au support NECE.");
        }
        return tickets.findByStatusOrderByUpdatedAtAsc("OPEN").stream().map(t -> TicketView.of(t, false)).toList();
    }

    private void add(Ticket t, String body, boolean staff) {
        TicketMessage m = new TicketMessage();
        m.setTicket(t);
        m.setAuthorId(AuthenticatedAccount.require().id());
        m.setFromSupport(staff);
        m.setBody(body);
        t.getMessages().add(m);
    }

    private Ticket visible(UUID id) {
        Ticket t = get(tickets, id, "Demande");
        if (!t.getAccountId().equals(AuthenticatedAccount.require().id()) && !support()) {
            throw new ForbiddenException("Cette demande n'est pas la vôtre.");
        }
        return t;
    }

    private static boolean support() {
        return TeacherScope.can("ROLE_SUPPORT") || TeacherScope.can("ROLE_SUPER_ADMIN");
    }
}
