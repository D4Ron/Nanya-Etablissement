package com.nanya.etablissement.core.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    /** Header of a response that brings the caller a newer token. */
    public static final String RENEWED = "X-Session-Token";
    private static final Duration RENEW_AFTER = Duration.ofDays(1);

    private final SecretKey key;
    private final long expirationMs;
    private final long rememberMs;

    /** remembered: a personal device that stays signed in, renewed each day it is used. */
    public record Session(UUID accountId, int version, boolean remembered, Instant issuedAt) {
        public boolean dueForRenewal() {
            return remembered && issuedAt.isBefore(Instant.now().minus(RENEW_AFTER));
        }
    }

    public JwtService(@Value("${nanya.jwt.secret}") String secret, @Value("${nanya.jwt.expiration-ms}") long expirationMs,
                      @Value("${nanya.session.remember-days}") int rememberDays) {
        byte[] bytes;
        try {
            bytes = Decoders.BASE64.decode(secret);
        } catch (RuntimeException e) {
            bytes = secret.getBytes(StandardCharsets.UTF_8);
        }
        if (bytes.length < 32) {
            throw new IllegalStateException("nanya.jwt.secret doit faire au moins 32 octets");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.expirationMs = expirationMs;
        this.rememberMs = Duration.ofDays(rememberDays).toMillis();
    }

    public String issue(UUID accountId, int version, boolean remembered) {
        return issue(accountId, version, remembered, Instant.now());
    }

    public String issue(UUID accountId, int version, boolean remembered, Instant at) {
        return Jwts.builder().subject(accountId.toString()).issuedAt(Date.from(at)).claim("v", version).claim("r", remembered)
                .expiration(Date.from(at.plusMillis(expirationMs(remembered)))).signWith(key).compact();
    }

    /** What the token says if it is valid, otherwise null. */
    public Session session(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            Integer version = claims.get("v", Integer.class);
            return new Session(UUID.fromString(claims.getSubject()), version == null ? 0 : version,
                    Boolean.TRUE.equals(claims.get("r", Boolean.class)), claims.getIssuedAt().toInstant());
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    public long expirationMs(boolean remembered) {
        return remembered ? rememberMs : expirationMs;
    }
}
