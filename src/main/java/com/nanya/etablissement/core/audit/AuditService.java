package com.nanya.etablissement.core.audit;

import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.tenancy.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.ObjectMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Writes the audit log with plain SQL, in the current transaction: if the change is rolled
 * back, so is its trace.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public void record(UUID establishmentId, String event, String entityType, String entityId, Map<String, ?> changes) {
        UUID establishment = establishmentId != null ? establishmentId : TenantContext.id();
        UUID account = AuthenticatedAccount.current().map(AuthenticatedAccount::id).orElse(null);
        jdbc.update("insert into audit_log (id, establishment_id, account_id, event, entity_type, entity_id, changes, ip, created_at) "
                        + "values (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), establishment, account, event, entityType, entityId,
                changes == null || changes.isEmpty() ? null : json.writeValueAsString(changes), ip(), Timestamp.from(Instant.now()));
    }

    private String ip() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            HttpServletRequest request = attributes.getRequest();
            return request.getRemoteAddr();
        }
        return null;
    }
}
