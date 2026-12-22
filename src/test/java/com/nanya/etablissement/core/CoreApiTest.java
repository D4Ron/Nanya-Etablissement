package com.nanya.etablissement.core;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CoreApiTest extends ApiTest {

    @Test
    void signInWithEmailOrALocalPhoneNumber() throws Exception {
        assertThat(login("direction@nanya.test")).isNotBlank();
        assertThat(login("DIRECTION@nanya.test")).isNotBlank();
        // +22890000001 on file, typed the local way
        assertThat(login("90 00 00 01")).isNotBlank();
        assertThat(login("+228 90 00 00 01")).isNotBlank();

        send(post("/api/auth/login"), "{\"identifier\":\"direction@nanya.test\",\"password\":\"wrong\"}", null, null)
                .andExpect(status().isUnauthorized());
        get("/api/me", null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void repeatedFailuresAreThrottled() throws Exception {
        for (int i = 0; i < 5; i++) {
            send(post("/api/auth/login"), "{\"identifier\":\"nobody-" + "x@nanya.test\",\"password\":\"x\"}", null, null)
                    .andExpect(status().isUnauthorized());
        }
        send(post("/api/auth/login"), "{\"identifier\":\"nobody-x@nanya.test\",\"password\":\"x\"}", null, null)
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void meListsEstablishmentsRolesAndModules() throws Exception {
        String token = login("direction@nanya.test");
        get("/api/me", token, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.establishments", hasSize(1)))
                .andExpect(jsonPath("$.establishments[0].slug").value("tokoin"))
                .andExpect(jsonPath("$.establishments[0].currencyCode").value("XOF"))
                .andExpect(jsonPath("$.establishments[0].roles", contains("DIRECTOR")))
                .andExpect(jsonPath("$.establishments[0].modules", hasItems("SCHOOL", "FINANCE", "PRESCHOOL")))
                .andExpect(jsonPath("$.establishments[0].permissions", hasItem("members.manage")));
    }

    @Test
    void anEstablishmentNeverSeesAnotherOnesData() throws Exception {
        String tokoin = login("direction@nanya.test");
        String bujumbura = login("direction.bujumbura@nanya.test");

        // Not a member there
        get("/api/campuses", tokoin, "bujumbura").andExpect(status().isForbidden());

        get("/api/campuses", tokoin, "tokoin").andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", everyItem(not(containsString("Rohero")))));
        var buju = get("/api/campuses", bujumbura, "bujumbura").andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))));
        String rohero = read(buju, "$[?(@.name == 'Campus Rohero')].id").replaceAll("[\\[\\]\"]", "");

        // A known id from another establishment is simply not found
        send(put("/api/campuses/" + rohero), "{\"name\":\"Piraté\"}", tokoin, "tokoin").andExpect(status().isNotFound());
        get("/api/campuses", bujumbura, "bujumbura").andExpect(jsonPath("$[*].name", hasItem("Campus Rohero")));
    }

    @Test
    void permissionsFollowTheRoleInThatEstablishment() throws Exception {
        String secretary = login("secretariat@nanya.test");
        String director = login("direction@nanya.test");

        get("/api/campuses", secretary, "tokoin").andExpect(status().isOk());
        send(post("/api/campuses"), "{\"name\":\"Annexe\"}", secretary, "tokoin").andExpect(status().isForbidden());
        send(post("/api/campuses"), "{\"name\":\"Annexe Bè\",\"city\":\"Lomé\"}", director, "tokoin").andExpect(status().isCreated());
        get("/api/audit", secretary, "tokoin").andExpect(status().isForbidden());
    }

    @Test
    void aSwitchedOffModuleIsRefusedByTheServer() throws Exception {
        String admin = login("admin@nanya.test");
        get("/api/test/university-probe", admin, "bujumbura").andExpect(status().isOk());
        get("/api/test/university-probe", admin, "tokoin").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("Université")));
        get("/api/test/university-probe", admin, null).andExpect(status().isBadRequest());
    }

    @Test
    void theGroupAdministratorCreatesEstablishmentsAndSwitchesModules() throws Exception {
        String admin = login("admin@nanya.test");
        String director = login("direction@nanya.test");

        send(post("/api/establishments"), """
                {"name":"Institut Nanya de Kara","slug":"kara","kind":"SCHOOL","countryCode":"tg","city":"Kara","modules":["FINANCE"]}
                """, director, null).andExpect(status().isForbidden());

        send(post("/api/establishments"), """
                {"name":"Institut Nanya de Kara","slug":"kara","kind":"SCHOOL","countryCode":"tg","city":"Kara","modules":["FINANCE"]}
                """, admin, null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.currencyCode").value("XOF"))
                // FINANCE needs SCHOOL: switched on with it
                .andExpect(jsonPath("$.modules", containsInAnyOrder("FINANCE", "SCHOOL")));

        send(put("/api/establishments/kara/modules"), "[\"UNIVERSITY\"]", admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.modules", containsInAnyOrder("UNIVERSITY", "ACADEMICS", "SCHOOL")));
        get("/api/test/university-probe", admin, "kara").andExpect(status().isOk());
    }

    @Test
    void aNewStaffMemberGetsATemporaryPasswordTheyMustChange() throws Exception {
        String director = login("direction@nanya.test");
        var added = send(post("/api/members"), """
                {"name":"Yao Koffi","phone":"92 11 22 33","role":"CASHIER"}
                """, director, "tokoin").andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountCreated").value(true))
                .andExpect(jsonPath("$.member.phone").value("+22892112233"));
        String temporary = read(added, "$.temporaryPassword");

        String cashier = login("92112233", temporary);
        get("/api/me", cashier, null).andExpect(jsonPath("$.mustChangePassword").value(true));
        get("/api/campuses", cashier, "tokoin").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("mot de passe provisoire")));

        send(post("/api/me/password"), "{\"currentPassword\":\"" + temporary + "\",\"newPassword\":\"caisse-2027\"}", cashier, null)
                .andExpect(status().isNoContent());
        // A new password ends the sessions opened with the old one.
        get("/api/campuses", cashier, "tokoin").andExpect(status().isUnauthorized());
        get("/api/campuses", login("92112233", "caisse-2027"), "tokoin").andExpect(status().isOk());

        // The same person added again keeps their account
        send(post("/api/members"), "{\"name\":\"Yao Koffi\",\"phone\":\"+22892112233\",\"role\":\"TEACHER\"}", director, "tokoin")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.accountCreated").value(false))
                .andExpect(jsonPath("$.temporaryPassword").doesNotExist());
    }

    @Test
    void changesAreInTheAuditLogWithoutSecrets() throws Exception {
        String director = login("direction@nanya.test");
        var created = send(post("/api/campuses"), "{\"name\":\"Campus Adidogomé\",\"city\":\"Lomé\"}", director, "tokoin")
                .andExpect(status().isCreated());
        String id = read(created, "$.id");
        send(put("/api/campuses/" + id), "{\"name\":\"Campus Adidogomé II\",\"city\":\"Lomé\"}", director, "tokoin").andExpect(status().isOk());

        get("/api/audit?entityType=Campus", director, "tokoin").andExpect(status().isOk())
                .andExpect(jsonPath("$[0].event").value("updated"))
                .andExpect(jsonPath("$[0].entityId").value(id))
                .andExpect(jsonPath("$[0].changes", containsString("Campus Adidogomé II")));

        send(post("/api/members"), "{\"name\":\"Essi Agbo\",\"email\":\"e.agbo@nanya.test\",\"role\":\"SECRETARY\"}", director, "tokoin")
                .andExpect(status().isCreated());
        get("/api/audit", director, "tokoin").andExpect(jsonPath("$[*].changes", everyItem(anyOf(nullValue(), not(containsString("$2a$"))))));
    }
}
