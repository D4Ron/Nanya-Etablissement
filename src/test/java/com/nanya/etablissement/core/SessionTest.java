package com.nanya.etablissement.core;

import com.nanya.etablissement.core.auth.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Devices that stay signed in: long sessions, renewed while used, ended by a new password. */
class SessionTest extends ApiTest {

    @Autowired
    JwtService jwt;

    private String signIn(String identifier, String password, boolean remember) throws Exception {
        var r = send(post("/api/auth/login"), "{\"identifier\":\"%s\",\"password\":\"%s\",\"remember\":%s}".formatted(identifier, password, remember), null, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresInMs").value(remember ? Duration.ofDays(30).toMillis() : Duration.ofHours(12).toMillis()));
        return read(r, "$.token");
    }

    @Test
    void aRememberedDeviceIsRenewedOnceADay() throws Exception {
        String token = signIn("comptabilite@nanya.test", "password", true);
        get("/api/me", token, null).andExpect(status().isOk()).andExpect(header().doesNotExist(JwtService.RENEWED));
        UUID id = jwt.session(token).accountId();

        String old = jwt.issue(id, 0, true, Instant.now().minus(Duration.ofDays(20)));
        String renewed = get("/api/me", old, null).andExpect(status().isOk()).andExpect(header().exists(JwtService.RENEWED))
                .andReturn().getResponse().getHeader(JwtService.RENEWED);
        assertThat(jwt.session(renewed).issuedAt()).isAfter(Instant.now().minus(Duration.ofMinutes(1)));
        get("/api/me", renewed, null).andExpect(status().isOk());

        // Too long without the server, or a shared computer after its 12 hours: sign in again.
        get("/api/me", jwt.issue(id, 0, true, Instant.now().minus(Duration.ofDays(31))), null).andExpect(status().isUnauthorized());
        get("/api/me", jwt.issue(id, 0, false, Instant.now().minus(Duration.ofHours(13))), null).andExpect(status().isUnauthorized());
        get("/api/me", jwt.issue(id, 0, false, Instant.now().minus(Duration.ofHours(11))), null)
                .andExpect(status().isOk()).andExpect(header().doesNotExist(JwtService.RENEWED));
    }

    @Test
    void aNewPasswordSignsTheOtherDevicesOut() throws Exception {
        String root = login("admin@nanya.test");
        var created = send(post("/api/admins/super"), "{\"name\":\"Session Test\",\"email\":\"session@nanya.test\"}", root, null)
                .andExpect(status().isCreated());
        String temporary = read(created, "$.temporaryPassword");
        String phone = signIn("session@nanya.test", temporary, true);
        String computer = signIn("session@nanya.test", temporary, true);

        String kept = send(post("/api/me/password"), "{\"currentPassword\":\"%s\",\"newPassword\":\"Nouveau-2026\"}".formatted(temporary), computer, null)
                .andExpect(status().isNoContent()).andReturn().getResponse().getHeader(JwtService.RENEWED);
        get("/api/me", kept, null).andExpect(status().isOk());
        get("/api/me", phone, null).andExpect(status().isUnauthorized());
        assertThat(jwt.session(kept).remembered()).isTrue();

        // A lost phone: resetting the password from the administrators' screen ends its session too.
        send(post("/api/admins/" + read(created, "$.accountId") + "/reset-password"), "{}", root, null).andExpect(status().isOk());
        get("/api/me", kept, null).andExpect(status().isUnauthorized());
    }
}
