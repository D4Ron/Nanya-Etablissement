package com.nanya.etablissement.core;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Super administrators (everything, everywhere) and administrators (chosen areas in exactly one establishment). */
class AdministratorsTest extends ApiTest {

    private static String id(String json) {
        return json.replaceAll("[\\[\\]\"]", "").split(",")[0];
    }

    /** Signs in with a temporary password, sets a real one, returns the new token. */
    private String firstSignIn(String identifier, String temporary) throws Exception {
        String t = login(identifier, temporary);
        send(post("/api/me/password"), "{\"currentPassword\":\"%s\",\"newPassword\":\"Nouveau-2026\"}".formatted(temporary), t, null)
                .andExpect(status().isNoContent());
        return login(identifier, "Nouveau-2026");
    }

    @Test
    void anAdministratorWorksOnlyInTheirAreasAndTheirOneEstablishment() throws Exception {
        String finance = login("admin.finances@nanya.test");
        get("/api/me", finance, null).andExpect(jsonPath("$.superAdmin").value(false))
                .andExpect(jsonPath("$.admin.domains", containsInAnyOrder("FINANCE", "SUPERVISION")))
                .andExpect(jsonPath("$.establishments[*].slug", contains("tokoin")))
                .andExpect(jsonPath("$.establishments[0].administered").value(true))
                .andExpect(jsonPath("$.establishments[0].permissions", hasItems("fees.manage", "payments.record", "students.view", "audit.view")))
                .andExpect(jsonPath("$.establishments[0].permissions", not(hasItem("students.manage"))))
                .andExpect(jsonPath("$.establishments[0].permissions", not(hasItem("members.manage"))));

        // Finance in their establishment, without any role in it; the other one is closed to them.
        get("/api/finance/standing", finance, "tokoin").andExpect(status().isOk());
        get("/api/finance/standing", finance, "bujumbura").andExpect(status().isForbidden());
        get("/api/establishments", finance, null).andExpect(jsonPath("$[*].slug", contains("tokoin")));
        // Supervision: everything visible, nothing else changeable.
        get("/api/members", finance, "tokoin").andExpect(status().isOk());
        get("/api/audit", finance, "tokoin").andExpect(status().isOk());
        send(post("/api/members"), "{\"name\":\"X\",\"email\":\"x1@nanya.test\",\"roles\":[\"SECRETARY\"]}", finance, "tokoin")
                .andExpect(status().isForbidden());
        send(post("/api/school/students"), "{\"firstName\":\"A\",\"lastName\":\"B\"}", finance, "tokoin").andExpect(status().isForbidden());
        // Not a super administrator: no establishments to create, no administrators to name.
        get("/api/admins", finance, null).andExpect(status().isForbidden());
        send(post("/api/establishments"), "{\"name\":\"X\",\"slug\":\"x-test\",\"kind\":\"SCHOOL\",\"countryCode\":\"TG\"}", finance, null)
                .andExpect(status().isForbidden());

        // The group view and the group report are for super administrators only.
        get("/api/group/overview", finance, null).andExpect(status().isForbidden());
        get("/api/academics/end-of-year-report?group=true", finance, "tokoin").andExpect(status().isForbidden());
        get("/api/academics/end-of-year-report", finance, "tokoin").andExpect(status().isOk());
        get("/api/group/overview", login("admin@nanya.test"), null).andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))))
                .andExpect(jsonPath("$[?(@.slug == 'tokoin')].latePupils", contains(greaterThanOrEqualTo(1))));
        get("/api/group/overview", login("direction@nanya.test"), null).andExpect(status().isForbidden());
    }

    @Test
    void aSuperAdministratorNamesAdministratorsWhoCannotEscalate() throws Exception {
        String root = login("admin@nanya.test");
        var overview = get("/api/admins", root, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.superAdmins[0].you").value(true))
                .andExpect(jsonPath("$.domains", hasSize(6)));
        String tokoin = id(read(overview, "$.establishments[?(@.slug == 'tokoin')].id"));

        var created = send(post("/api/admins"), """
                {"name":"Sena Agbo","email":"s.agbo@nanya.test","domains":["ENROLMENT","ADMINISTRATION"],
                 "establishmentId":"%s","note":"Scolarité Tokoin"}""".formatted(tokoin), root, null)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.accountCreated").value(true));
        String accountId = read(created, "$.accountId");
        String sena = firstSignIn("s.agbo@nanya.test", read(created, "$.temporaryPassword"));

        // In scope: enrolment and administration. Out of scope: the other establishment.
        get("/api/school/students", sena, "tokoin").andExpect(status().isOk());
        get("/api/members", sena, "tokoin").andExpect(status().isOk());
        get("/api/school/students", sena, "bujumbura").andExpect(status().isForbidden());
        get("/api/finance/standing", sena, "tokoin").andExpect(status().isForbidden());

        // No escalation: no role for oneself, no role wider than one's areas, no touching another administrator.
        send(post("/api/members"), "{\"name\":\"Sena Agbo\",\"email\":\"s.agbo@nanya.test\",\"roles\":[\"PARENT\"]}", sena, "tokoin")
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message", containsString("lui-même")));
        send(post("/api/members"), "{\"name\":\"Comptable\",\"email\":\"c2@nanya.test\",\"roles\":[\"ACCOUNTANT\"]}", sena, "tokoin")
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message", containsString("périmètre")));
        send(post("/api/members"), "{\"name\":\"Yawa Kpodar\",\"email\":\"admin.finances@nanya.test\",\"roles\":[\"SECRETARY\"]}", login("direction@nanya.test"), "tokoin")
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message", containsString("administration")));

        // An administrator is always attached to one establishment: neither none nor several.
        send(put("/api/admins/" + accountId), "{\"domains\":[\"ENROLMENT\"]}", root, null)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("rattaché")));

        // Moving them to another one takes effect at the next request, and closes the first.
        String bujumbura = id(read(overview, "$.establishments[?(@.slug == 'bujumbura')].id"));
        send(put("/api/admins/" + accountId), "{\"domains\":[\"ENROLMENT\"],\"establishmentId\":\"%s\"}".formatted(bujumbura), root, null)
                .andExpect(jsonPath("$.establishment.slug").value("bujumbura")).andExpect(jsonPath("$.domainLabels", contains("Scolarité")));
        get("/api/school/students", sena, "bujumbura").andExpect(status().isOk());
        get("/api/school/students", sena, "tokoin").andExpect(status().isForbidden());
        get("/api/members", sena, "bujumbura").andExpect(status().isForbidden());

        // A super administrator resets an administrator's password; an establishment's director cannot.
        send(post("/api/admins/" + accountId + "/reset-password"), "{}", root, null).andExpect(jsonPath("$.temporaryPassword", hasLength(10)));

        // Revoking leaves the account but closes the doors.
        send(delete("/api/admins/" + accountId), "{}", root, null).andExpect(status().isNoContent());
        assertThat(read(get("/api/admins", root, null), "$.admins[*].name")).doesNotContain("Sena Agbo");
    }

    @Test
    void thereIsAlwaysOneSuperAdministratorAndNobodyDemotesThemselves() throws Exception {
        String root = login("admin@nanya.test");
        String me = read(get("/api/me", root, null), "$.id");
        send(delete("/api/admins/super/" + me), "{}", root, null).andExpect(status().isBadRequest());

        var second = send(post("/api/admins/super"), "{\"name\":\"Deuxième Super\",\"email\":\"super2@nanya.test\"}", root, null)
                .andExpect(status().isCreated());
        String other = read(second, "$.accountId");
        String token = firstSignIn("super2@nanya.test", read(second, "$.temporaryPassword"));
        // Attached to no establishment, yet full access to every one of them.
        get("/api/me", token, null).andExpect(jsonPath("$.superAdmin").value(true)).andExpect(jsonPath("$.establishments", hasSize(0)));
        get("/api/establishments", token, null).andExpect(jsonPath("$[*].slug", hasItems("tokoin", "bujumbura")));
        get("/api/notifications/unread-count", token, null).andExpect(status().isOk());
        get("/api/finance/standing", token, "tokoin").andExpect(status().isOk());
        get("/api/school/students", token, "bujumbura").andExpect(status().isOk());
        get("/api/group/overview", token, null).andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))));

        send(delete("/api/admins/super/" + other), "{}", root, null).andExpect(status().isNoContent());
        get("/api/school/students", token, "bujumbura").andExpect(status().isForbidden());
    }
}
