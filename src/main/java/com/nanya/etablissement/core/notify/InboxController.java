package com.nanya.etablissement.core.notify;

import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.core.common.NotFoundException;
import com.nanya.etablissement.core.identity.AccountRepository;
import com.nanya.etablissement.core.identity.Account;
import com.nanya.etablissement.core.identity.MembershipRepository;
import com.nanya.etablissement.core.identity.Role;
import com.nanya.etablissement.core.tenancy.TenantContext;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The bell: each account's in-app notifications, and announcements to many people at once. */
@Tag(name = "Notifications")
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Transactional
public class InboxController {

    private final InboxRepository items;
    private final Inbox inbox;
    private final MembershipRepository memberships;
    private final AccountRepository accounts;

    public record ItemView(UUID id, String type, String title, String message, String link, Instant at, boolean read) {
        static ItemView of(InboxItem i) {
            return new ItemView(i.getId(), i.getType(), i.getTitle(), i.getMessage(), i.getLink(), i.getCreatedAt(), i.getReadAt() != null);
        }
    }

    /** roles: within the establishment of X-Establishment (empty = everyone there). Without it: the whole platform. */
    public record Broadcast(@NotBlank @Size(max = 255) String title, @Size(max = 2000) String message, String link, Set<Role> roles) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<ItemView> mine(@RequestParam(defaultValue = "false") boolean unreadOnly) {
        UUID me = AuthenticatedAccount.require().id();
        var page = PageRequest.of(0, 100);
        return (unreadOnly ? items.findByAccountIdAndReadAtIsNullOrderByCreatedAtDesc(me, page)
                : items.findByAccountIdOrderByCreatedAtDesc(me, page)).stream().map(ItemView::of).toList();
    }

    @GetMapping("/unread-count")
    @Transactional(readOnly = true)
    public Map<String, Long> unread() {
        return Map.of("count", items.countByAccountIdAndReadAtIsNull(AuthenticatedAccount.require().id()));
    }

    @PostMapping("/{id}/read")
    public ItemView read(@PathVariable UUID id) {
        InboxItem i = own(id);
        if (i.getReadAt() == null) {
            i.setReadAt(Instant.now());
        }
        return ItemView.of(i);
    }

    @PostMapping("/read-all")
    public Map<String, Integer> readAll() {
        return Map.of("updated", items.markAllRead(AuthenticatedAccount.require().id(), Instant.now()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        items.delete(own(id));
    }

    @Operation(summary = "Envoyer une annonce : à un établissement (direction ; enseignants vers élèves et parents) ou à toute la plateforme (équipe NECE)")
    @PostMapping("/broadcast")
    public Map<String, Integer> broadcast(@Valid @RequestBody Broadcast r) {
        var tenant = TenantContext.current();
        Set<Role> roles = r.roles() == null ? Set.of() : r.roles();
        if (tenant.isEmpty()) {
            if (!can("ROLE_SUPER_ADMIN") && !can("ROLE_SUPPORT")) {
                throw new ForbiddenException("Réservé à l'équipe NECE. Pour un établissement, indiquez X-Establishment.");
            }
            if (!roles.isEmpty()) {
                throw new BadRequestException("Les rôles se choisissent dans un établissement.");
            }
            List<UUID> all = accounts.findAll().stream().filter(Account::isEnabled).map(Account::getId).toList();
            return Map.of("sent", inbox.sendAll(all, "ANNOUNCEMENT", r.title(), r.message(), r.link(), null));
        }
        boolean manager = can("members.manage");
        if (!manager) {
            if (!can("grades.enter")) {
                throw new ForbiddenException("Vous ne pouvez pas envoyer d'annonce dans cet établissement.");
            }
            if (roles.isEmpty() || !Set.of(Role.STUDENT, Role.PARENT).containsAll(roles)) {
                throw new ForbiddenException("Un enseignant écrit aux élèves et aux parents.");
            }
        }
        UUID school = tenant.get().id();
        List<UUID> targets = memberships.findByEstablishmentIdOrderByAccountNameAsc(school).stream()
                .filter(m -> m.isActive() && (roles.isEmpty() || roles.contains(m.getRole())))
                .map(m -> m.getAccount().getId()).toList();
        return Map.of("sent", inbox.sendAll(targets, "ANNOUNCEMENT", r.title(), r.message(), r.link(), school));
    }

    private static boolean can(String authority) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).anyMatch(authority::equals);
    }

    private InboxItem own(UUID id) {
        return items.findByIdAndAccountId(id, AuthenticatedAccount.require().id())
                .orElseThrow(() -> new NotFoundException("Notification introuvable."));
    }
}
