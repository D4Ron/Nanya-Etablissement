package com.nanya.etablissement.core;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Fee colours and deadlines, badges and gate scanners, people with several roles. */
class FeeAccessTest extends ApiTest {

    private static String first(String json) {
        return json.replaceAll("[\\[\\]\"]", "").split(",")[0];
    }

    private String classId(String token, String name) throws Exception {
        return first(read(get("/api/school/classes", token, "tokoin"), "$[?(@.name == '" + name + "')].id"));
    }

    private String badgeOf(String token, String lastName) throws Exception {
        String code = first(read(get("/api/access/badges?classId=" + classId(token, "3e A"), token, "tokoin"),
                "$[?(@.student =~ /" + lastName + ".*/)].code"));
        return "null".equals(code) ? "" : code;
    }

    @Test
    void eachPupilHasAColourFromTheDeadlines() throws Exception {
        String accountant = login("comptabilite@nanya.test");
        var all = get("/api/finance/standing", accountant, "tokoin").andExpect(status().isOk())
                .andExpect(jsonPath("$.settings.warningDays").value(7))
                .andExpect(jsonPath("$.settings.blockAccess").value(false));
        assertThat(read(all, "$.pupils[?(@.student =~ /SOSSOU.*/)].level")).contains("GREEN");
        assertThat(read(all, "$.pupils[?(@.student =~ /KOUMA.*/)].level")).contains("GREEN");
        assertThat(read(all, "$.pupils[?(@.student =~ /LAWSON.*/)].level")).contains("RED");
        assertThat(read(all, "$.pupils[?(@.student =~ /.*Akossiwa.*/)].level")).contains("YELLOW");
        // Without blocking, red pupils keep their access.
        assertThat(read(all, "$.pupils[?(@.student =~ /LAWSON.*/)].accessAllowed")).contains("true");
        get("/api/finance/standing?level=RED", accountant, "tokoin").andExpect(jsonPath("$.pupils[*].level", everyItem(is("RED"))));

        // The family sees the same colour for its child.
        String parent = login("parent@nanya.test");
        String akossiwa = first(read(get("/api/portal/children", parent, "tokoin"), "$[?(@.name =~ /.*Akossiwa.*/)].id"));
        get("/api/portal/children/" + akossiwa + "/standing", parent, "tokoin").andExpect(jsonPath("$.level").value("YELLOW"))
                .andExpect(jsonPath("$.message", startsWith("Échéance de 5")));

        // Reminders: counted first, then sent to the families.
        send(post("/api/finance/reminders"), "{\"levels\":[\"YELLOW\"],\"dryRun\":true}", accountant, "tokoin")
                .andExpect(jsonPath("$.pupils").value(greaterThanOrEqualTo(1))).andExpect(jsonPath("$.sent").value(false));
        send(post("/api/finance/reminders"), "{\"levels\":[\"YELLOW\"]}", accountant, "tokoin")
                .andExpect(jsonPath("$.messages").value(greaterThanOrEqualTo(1)));
        // A cashier sees colours but does not change the rules.
        send(put("/api/finance/settings"), "{\"warningDays\":3,\"graceDays\":0,\"blockAccess\":true}", login("secretariat@nanya.test"), "tokoin")
                .andExpect(status().isForbidden());
    }

    @Test
    void badgesOpenTheGateUnlessFeesAreLateAndBlockingIsOn() throws Exception {
        String director = login("direction@nanya.test");
        String gate = login("accueil@nanya.test");
        String lawson = badgeOf(director, "LAWSON");
        String kouma = badgeOf(director, "KOUMA");
        assertThat(lawson).startsWith("NY").hasSize(22);

        // Blocking off: a red pupil is let in, and the gate is told to send the family to the accounts office.
        send(post("/api/access/scan"), "{\"code\":\"%s\"}".formatted(lawson), gate, "tokoin")
                .andExpect(jsonPath("$.decision").value("ALLOWED")).andExpect(jsonPath("$.level").value("RED"));

        send(put("/api/finance/settings"), "{\"warningDays\":7,\"graceDays\":0,\"blockAccess\":true}", director, "tokoin").andExpect(status().isOk());
        try {
            var refused = send(post("/api/access/scan"), "{\"code\":\"%s\"}".formatted(lawson.toLowerCase()), gate, "tokoin")
                    .andExpect(jsonPath("$.decision").value("DENIED")).andExpect(jsonPath("$.open").value(false))
                    .andExpect(jsonPath("$.student", startsWith("LAWSON")));
            // Whoever stands at the gate never sees the family's debts.
            assertThat(read(refused, "$.message")).doesNotContainPattern("\\d");
            send(post("/api/access/scan"), "{\"code\":\"%s\"}".formatted(kouma), gate, "tokoin")
                    .andExpect(jsonPath("$.decision").value("ALLOWED")).andExpect(jsonPath("$.level").value("GREEN"));

            // A director's waiver lets the pupil in until its date.
            String pupil = first(read(get("/api/access/badges?classId=" + classId(director, "3e A"), director, "tokoin"),
                    "$[?(@.student =~ /LAWSON.*/)].studentId"));
            send(post("/api/finance/students/" + pupil + "/waiver"), "{\"until\":\"%s\",\"reason\":\"Échéancier convenu\"}"
                    .formatted(LocalDate.now().plusDays(10)), director, "tokoin").andExpect(status().isCreated())
                    .andExpect(jsonPath("$.accessAllowed").value(true));
            send(post("/api/access/scan"), "{\"code\":\"%s\"}".formatted(lawson), gate, "tokoin").andExpect(jsonPath("$.decision").value("ALLOWED"));
            send(delete("/api/finance/students/" + pupil + "/waiver"), "{}", director, "tokoin").andExpect(jsonPath("$.accessAllowed").value(false));
        } finally {
            send(put("/api/finance/settings"), "{\"warningDays\":7,\"graceDays\":0,\"blockAccess\":false}", director, "tokoin");
        }

        // Unknown and deactivated badges.
        send(post("/api/access/scan"), "{\"code\":\"NY-FAKE-0000\"}", gate, "tokoin").andExpect(jsonPath("$.title").value("Badge inconnu"));
        String koumaBadge = first(read(get("/api/access/badges?classId=" + classId(director, "3e A"), director, "tokoin"),
                "$[?(@.student =~ /KOUMA.*/)].badgeId"));
        send(delete("/api/access/badges/" + koumaBadge + "?reason=Perdu"), "{}", director, "tokoin").andExpect(jsonPath("$.active").value(false));
        send(post("/api/access/scan"), "{\"code\":\"%s\"}".formatted(kouma), gate, "tokoin").andExpect(jsonPath("$.title").value("Badge désactivé"));
        assertThat(badgeOf(director, "KOUMA")).isEmpty();
        send(post("/api/access/classes/" + classId(director, "3e A") + "/badges"), "{}", director, "tokoin").andExpect(jsonPath("$.issued").value(1));
        assertThat(badgeOf(director, "KOUMA")).isNotEqualTo(kouma).startsWith("NY");

        // Cards to print, the log, and what the gate role may not do.
        get("/api/access/cards?classId=" + classId(director, "3e A"), director, "tokoin").andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));
        get("/api/access/events", director, "tokoin").andExpect(jsonPath("$[0].where").value("Accueil"));
        get("/api/access/badges", gate, "tokoin").andExpect(status().isForbidden());
        get("/api/finance/standing", gate, "tokoin").andExpect(status().isForbidden());
    }

    @Test
    void gateScannersUseTheirOwnKey() throws Exception {
        String director = login("direction@nanya.test");
        String key = read(send(post("/api/access/devices"), "{\"name\":\"Portail principal\",\"location\":\"Rue des écoles\"}", director, "tokoin")
                .andExpect(status().isCreated()), "$.key");
        assertThat(key).startsWith("tokoin.");
        String sossou = badgeOf(director, "SOSSOU");

        mvc.perform(post("/api/access/device/scan").header("X-Device-Key", key).contentType("application/json").content("{\"code\":\"%s\"}".formatted(sossou)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.open").value(true)).andExpect(jsonPath("$.level").value("GREEN"));
        mvc.perform(post("/api/access/device/scan").header("X-Device-Key", key + "x").contentType("application/json").content("{\"code\":\"%s\"}".formatted(sossou)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/access/device/scan").header("X-Device-Key", "bujumbura.whatever").contentType("application/json").content("{\"code\":\"x\"}"))
                .andExpect(status().isNotFound());
        get("/api/access/events", director, "tokoin").andExpect(jsonPath("$[0].where").value("Portail principal"));

        // An establishment without the module has no badges at all.
        send(post("/api/access/scan"), "{\"code\":\"%s\"}".formatted(sossou), login("direction.bujumbura@nanya.test"), "bujumbura")
                .andExpect(status().is4xxClientError());
    }

    @Test
    void onePersonCanHoldSeveralRoles() throws Exception {
        String director = login("direction@nanya.test");
        var added = send(post("/api/members"), "{\"name\":\"Edem Kpodar\",\"email\":\"e.kpodar@nanya.test\",\"roles\":[\"ACCOUNTANT\",\"CASHIER\"]}", director, "tokoin")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.members", hasSize(2))).andExpect(jsonPath("$.accountCreated").value(true));
        assertThat(read(added, "$.temporaryPassword")).hasSize(10);
        // Adding a role later keeps the account and its password.
        send(post("/api/members"), "{\"name\":\"Edem Kpodar\",\"email\":\"e.kpodar@nanya.test\",\"roles\":[\"TEACHER\"]}", director, "tokoin")
                .andExpect(jsonPath("$.accountCreated").value(false)).andExpect(jsonPath("$.temporaryPassword").doesNotExist());
        assertThat(read(get("/api/members", director, "tokoin"), "$[?(@.email == 'e.kpodar@nanya.test')].role"))
                .contains("ACCOUNTANT", "CASHIER", "TEACHER");
        send(post("/api/members"), "{\"name\":\"Nobody\",\"email\":\"nobody@nanya.test\",\"roles\":[]}", director, "tokoin").andExpect(status().isBadRequest());

        // The demo receptionist is also a parent: both spaces, rights of both roles.
        String gate = login("accueil@nanya.test");
        get("/api/me", gate, null).andExpect(jsonPath("$.establishments[0].roles", containsInAnyOrder("GATEKEEPER", "PARENT")))
                .andExpect(jsonPath("$.establishments[0].permissions", hasItems("access.scan", "portal.family")));
        get("/api/portal/children", gate, "tokoin").andExpect(jsonPath("$[*].name", hasItem(containsString("ADJAVON"))));
    }
}
