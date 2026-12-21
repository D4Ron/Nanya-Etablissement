package com.nanya.etablissement.core;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A device that was offline sends its classroom entries again: each is applied once. */
class OfflineSyncTest extends ApiTest {

    @Autowired
    JdbcTemplate jdbc;

    private String first(String json) {
        return json.replaceAll("[\\[\\]\"]", "").split(",")[0];
    }

    @Test
    void aWriteSentTwiceWithTheSameKeyIsAppliedOnce() throws Exception {
        String teacher = login("k.amouzou@nanya.test");
        String director = login("direction@nanya.test");
        String c3 = first(read(get("/api/school/classes", director, "tokoin"), "$[?(@.name == '3e A')].id"));
        String maths = first(read(get("/api/academics/classes/" + c3 + "/assignments", director, "tokoin"), "$[?(@.subject == 'Mathématiques')].id"));
        String body = "{\"assignmentId\":\"%s\",\"taughtOn\":\"2026-12-18\",\"title\":\"Fractions (hors connexion)\"}".formatted(maths);
        long before = jdbc.queryForObject("select count(*) from lesson_logs", Long.class);

        String id = read(send(post("/api/academics/lessons").header("Idempotency-Key", "k-offline-1"), body, teacher, "tokoin")
                .andExpect(status().isCreated()), "$.id");
        send(post("/api/academics/lessons").header("Idempotency-Key", "k-offline-1"), body, teacher, "tokoin")
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.id").value(id));
        assertThat(jdbc.queryForObject("select count(*) from lesson_logs", Long.class)).isEqualTo(before + 1);

        // The same key for another request is refused; another key is a new write.
        send(post("/api/academics/attendance").header("Idempotency-Key", "k-offline-1"),
                "{\"classId\":\"%s\",\"marks\":[]}".formatted(c3), teacher, "tokoin").andExpect(status().is(422));
        send(post("/api/academics/lessons").header("Idempotency-Key", "k-offline-2"), body, teacher, "tokoin")
                .andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("select count(*) from lesson_logs", Long.class)).isEqualTo(before + 2);

        // One answer kept per key and account, however often the device sends it again.
        assertThat(jdbc.queryForObject("select count(*) from idempotent_requests where idem_key = 'k-offline-1'", Long.class)).isEqualTo(1);
    }

    @Test
    void aReadOnlyStandbyDatabaseAnswersServiceUnavailable() {
        assertThat(com.nanya.etablissement.core.common.GlobalExceptionHandler.databaseUnavailable(
                new RuntimeException("commit failed", new SQLException("cannot execute INSERT in a read-only transaction", "25006")))).isTrue();
        assertThat(com.nanya.etablissement.core.common.GlobalExceptionHandler.databaseUnavailable(
                new SQLException("Connection refused", "08001"))).isTrue();
        assertThat(com.nanya.etablissement.core.common.GlobalExceptionHandler.databaseUnavailable(
                new SQLException("duplicate key", "23505"))).isFalse();
    }
}
