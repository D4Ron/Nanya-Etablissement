package com.nanya.etablissement.core.common;

import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Offline sync: the web application sends classroom writes (roll call, marks, lesson log) with an
 * {@code Idempotency-Key}. When a device that was offline sends them again, or resends one whose
 * answer it never got, the write is applied once and the first answer is returned again.
 * Runs after Spring Security, so the account is known; keys belong to one account.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyFilter extends OncePerRequestFilter {

    public static final String HEADER = "Idempotency-Key";
    private static final Set<String> WRITES = Set.of("POST", "PUT", "PATCH", "DELETE");
    private static final int MAX_BODY = 64 * 1024;

    public interface Repo extends JpaRepository<IdempotentRequest, UUID> {
        Optional<IdempotentRequest> findByAccountIdAndKey(UUID accountId, String key);

        @Modifying
        @Transactional
        @Query("delete from IdempotentRequest r where r.createdAt < :before")
        int deleteOlderThan(@Param("before") Instant before);
    }

    private final Repo requests;

    @org.springframework.beans.factory.annotation.Value("${nanya.session.remember-days}")
    private int rememberDays;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !WRITES.contains(request.getMethod()) || request.getHeader(HEADER) == null
                || !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<AuthenticatedAccount> account = AuthenticatedAccount.current();
        String key = request.getHeader(HEADER).trim();
        if (account.isEmpty() || key.isEmpty()) {
            chain.doFilter(request, response);
            return;
        }
        if (key.length() > 80) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Idempotency-Key trop longue (80 caractères au plus)");
            return;
        }
        UUID accountId = account.get().id();
        Optional<IdempotentRequest> previous = find(accountId, key);
        if (previous.isPresent()) {
            replay(previous.get(), request, response);
            return;
        }
        ContentCachingResponseWrapper wrapper = new ContentCachingResponseWrapper(response);
        chain.doFilter(request, wrapper);
        int status = wrapper.getStatus();
        if (status >= 200 && status < 300) {
            remember(accountId, key, request, wrapper);
        }
        wrapper.copyBodyToResponse();
    }

    private Optional<IdempotentRequest> find(UUID accountId, String key) {
        try {
            return requests.findByAccountIdAndKey(accountId, key);
        } catch (RuntimeException e) {
            return Optional.empty();   // database unavailable: the request itself will say so
        }
    }

    private void replay(IdempotentRequest r, HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!r.getMethod().equals(request.getMethod()) || !r.getPath().equals(request.getRequestURI())) {
            response.sendError(422, "Cette Idempotency-Key a déjà servi pour une autre requête");
            return;
        }
        response.setStatus(r.getStatus());
        response.setHeader("Idempotent-Replayed", "true");
        if (r.getContentType() != null) {
            response.setContentType(r.getContentType());
        }
        if (r.getBody() != null) {
            byte[] bytes = r.getBody().getBytes(StandardCharsets.UTF_8);
            response.setContentLength(bytes.length);
            response.getOutputStream().write(bytes);
        }
    }

    private void remember(UUID accountId, String key, HttpServletRequest request, ContentCachingResponseWrapper wrapper) {
        try {
            IdempotentRequest r = new IdempotentRequest();
            r.setAccountId(accountId);
            r.setKey(key);
            r.setMethod(request.getMethod());
            r.setPath(request.getRequestURI().length() > 300 ? request.getRequestURI().substring(0, 300) : request.getRequestURI());
            r.setStatus(wrapper.getStatus());
            r.setContentType(wrapper.getContentType());
            byte[] body = wrapper.getContentAsByteArray();
            r.setBody(body.length == 0 || body.length > MAX_BODY ? null : new String(body, StandardCharsets.UTF_8));
            requests.save(r);
        } catch (RuntimeException e) {
            // Two copies at the same instant, or a read-only database: the write itself went through.
            log.debug("Idempotency-Key not kept: {}", e.getMessage());
        }
    }

    /** Keys are needed while a device may still resend: longer than it can stay signed in offline. */
    @Scheduled(cron = "0 40 3 * * *")
    public void forgetOldKeys() {
        int days = Math.max(7, rememberDays + 7);
        try {
            int n = requests.deleteOlderThan(Instant.now().minus(Duration.ofDays(days)));
            if (n > 0) {
                log.info("{} old idempotency keys removed", n);
            }
        } catch (RuntimeException e) {
            log.warn("Could not remove old idempotency keys: {}", e.getMessage());
        }
    }
}
