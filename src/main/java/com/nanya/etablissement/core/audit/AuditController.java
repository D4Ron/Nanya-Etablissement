package com.nanya.etablissement.core.audit;

import com.nanya.etablissement.core.tenancy.TenantContext;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Tag(name = "Journal d'activité")
@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditRepository entries;

    public record EntryDto(UUID id, Instant at, UUID accountId, String event, String entityType, String entityId, String changes) {
        static EntryDto from(AuditEntry e) {
            return new EntryDto(e.getId(), e.getCreatedAt(), e.getAccountId(), e.getEvent(), e.getEntityType(), e.getEntityId(), e.getChanges());
        }
    }

    @GetMapping
    @PreAuthorize("hasAuthority('audit.view')")
    public List<EntryDto> list(@RequestParam(required = false) String entityType, @RequestParam(defaultValue = "0") int page) {
        UUID establishment = TenantContext.require().id();
        PageRequest request = PageRequest.of(Math.max(page, 0), 100);
        var found = entityType == null
                ? entries.findByEstablishmentIdOrderByCreatedAtDesc(establishment, request)
                : entries.findByEstablishmentIdAndEntityTypeOrderByCreatedAtDesc(establishment, entityType, request);
        return found.stream().map(EntryDto::from).toList();
    }
}
