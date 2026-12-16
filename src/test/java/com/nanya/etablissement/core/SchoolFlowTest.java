package com.nanya.etablissement.core;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** A school day through the API, on the demo school (tokoin) and university (bujumbura). */
class SchoolFlowTest extends ApiTest {

    @Autowired
    JdbcTemplate jdbc;

    private String classId(String token, String establishment, String name) throws Exception {
        return read(get("/api/school/classes", token, establishment), "$[?(@.name == '" + name + "')].id").replaceAll("[\\[\\]\"]", "");
    }

    private String first(String json) {
        return json.replaceAll("[\\[\\]\"]", "").split(",")[0];
    }

    private long messagesTo(String phone, String kind) {
        return jdbc.queryForObject("select count(*) from outbound_messages where recipient = ? and kind = ?", Long.class, phone, kind);
    }

    @Test
    void theSecretaryEnrolsAPupilWithAParentInOneStep() throws Exception {
        String secretary = login("secretariat@nanya.test");
        String c3 = classId(secretary, "tokoin", "3e A");
        send(post("/api/school/students"), """
                {"firstName":"Mawuli","lastName":"Doe","gender":"M","birthDate":"2012-05-01","classId":"%s",
                 "guardian":{"firstName":"Kofi","lastName":"Doe","phone":"93 00 11 22","relationship":"FATHER"}}
                """.formatted(c3), secretary, "tokoin").andExpect(status().isCreated())
                .andExpect(jsonPath("$.student.matricule", startsWith("NY-")))
                .andExpect(jsonPath("$.student.lastName").value("DOE"))
                .andExpect(jsonPath("$.history[0].className").value("3e A"))
                .andExpect(jsonPath("$.guardians[0].phone").value("+22893001122"));
    }

    @Test
    void rollCallTextsTheFamilyOfAnAbsentPupil() throws Exception {
        String teacher = login("k.amouzou@nanya.test");
        String c3 = classId(teacher, "tokoin", "3e A");
        String pupil = first(read(get("/api/school/classes/" + c3 + "/students", teacher, "tokoin"), "$[?(@.lastName == 'KOUMA')].id"));
        long before = messagesTo("+22890112233", "attendance");
        send(post("/api/academics/attendance"), """
                {"classId":"%s","date":"2026-11-02","marks":[{"studentId":"%s","status":"ABSENT"}]}
                """.formatted(c3, pupil), teacher, "tokoin").andExpect(status().isOk()).andExpect(jsonPath("$.familiesTexted").value(1));
        assertThat(messagesTo("+22890112233", "attendance")).isEqualTo(before + 1);
    }

    @Test
    void aTeacherGradesOnlyTheirOwnSubjectAndFamiliesSeeOnlyPublishedMarks() throws Exception {
        String teacher = login("k.amouzou@nanya.test");
        String director = login("direction@nanya.test");
        String parent = login("parent@nanya.test");
        String c3 = classId(director, "tokoin", "3e A");
        var assignments = get("/api/academics/classes/" + c3 + "/assignments", director, "tokoin");
        String maths = first(read(assignments, "$[?(@.subject == 'Mathématiques')].id"));
        String french = first(read(assignments, "$[?(@.subject == 'Français')].id"));
        String year = first(read(get("/api/school/years", director, "tokoin"), "$[*].id"));
        String t1 = first(read(get("/api/school/years/" + year + "/periods", director, "tokoin"), "$[*].id"));

        send(post("/api/academics/assessments"), "{\"assignmentId\":\"%s\",\"periodId\":\"%s\",\"title\":\"Dictée\"}".formatted(french, t1), teacher, "tokoin")
                .andExpect(status().isForbidden());
        String test = read(send(post("/api/academics/assessments"),
                "{\"assignmentId\":\"%s\",\"periodId\":\"%s\",\"title\":\"Interrogation\",\"maxScore\":10}".formatted(maths, t1), teacher, "tokoin")
                .andExpect(status().isCreated()), "$.id");
        String kossi = first(read(get("/api/school/classes/" + c3 + "/students", teacher, "tokoin"), "$[?(@.firstName == 'Kossi')].id"));
        send(put("/api/academics/assessments/" + test + "/grades"), "[{\"studentId\":\"%s\",\"score\":12}]".formatted(kossi), teacher, "tokoin")
                .andExpect(status().isBadRequest());
        send(put("/api/academics/assessments/" + test + "/grades"), "[{\"studentId\":\"%s\",\"score\":7.5}]".formatted(kossi), teacher, "tokoin")
                .andExpect(status().isOk());

        get("/api/portal/children/" + kossi + "/grades", parent, "tokoin").andExpect(status().isOk())
                .andExpect(jsonPath("$[*].assessment", not(hasItem("Interrogation"))));
        send(post("/api/academics/assessments/" + test + "/publish"), "", teacher, "tokoin").andExpect(status().isForbidden());
        send(post("/api/academics/assessments/" + test + "/publish"), "", director, "tokoin").andExpect(status().isOk())
                .andExpect(jsonPath("$.familiesTexted").value(1));
        get("/api/portal/children/" + kossi + "/grades", parent, "tokoin")
                .andExpect(jsonPath("$[*].assessment", hasItem("Interrogation")));
        assertThat(jdbc.queryForObject("select count(*) from outbound_messages where recipient = '+22891234567' and body like '%7,5/10%'", Long.class)
                .intValue() + jdbc.queryForObject("select count(*) from outbound_messages where recipient = '+22891234567' and body like '%7.5/10%'", Long.class).intValue())
                .isEqualTo(1);

        // Report card PDF for the office; the parent's children only.
        var pdf = get("/api/academics/students/" + kossi + "/report-card?periodId=" + t1, director, "tokoin").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
        get("/api/portal/children", parent, "tokoin").andExpect(jsonPath("$[*].name", containsInAnyOrder("MENSAH Kossi", "MENSAH Akossiwa")));
        String other = first(read(get("/api/school/classes/" + c3 + "/students", director, "tokoin"), "$[?(@.lastName == 'LAWSON')].id"));
        get("/api/portal/children/" + other + "/grades", parent, "tokoin").andExpect(status().isForbidden());
    }

    @Test
    void theTimetableRefusesClashes() throws Exception {
        String director = login("direction@nanya.test");
        String c3 = classId(director, "tokoin", "3e A");
        String french = first(read(get("/api/academics/classes/" + c3 + "/assignments", director, "tokoin"), "$[?(@.subject == 'Français')].id"));
        send(post("/api/academics/timetable"), "{\"assignmentId\":\"%s\",\"weekday\":1,\"startsAt\":\"08:00\",\"endsAt\":\"09:00\"}".formatted(french),
                director, "tokoin").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("3e A")));
        send(post("/api/academics/timetable"), "{\"assignmentId\":\"%s\",\"weekday\":2,\"startsAt\":\"08:00\",\"endsAt\":\"09:00\"}".formatted(french),
                director, "tokoin").andExpect(status().isCreated());
    }

    @Test
    void moneyFromTheDeskTheBankAndMobileMoneyEndsOnTheInvoice() throws Exception {
        String cashier = login("comptabilite@nanya.test");
        String parent = login("parent@nanya.test");
        String c3 = classId(cashier, "tokoin", "3e A");
        String pupil = first(read(get("/api/school/classes/" + c3 + "/students", cashier, "tokoin"), "$[?(@.lastName == 'AGBEKO')].id"));
        var invoices = get("/api/finance/students/" + pupil + "/invoices", cashier, "tokoin").andExpect(jsonPath("$[0].total").value(175000));
        String invoice = first(read(invoices, "$[*].id"));

        send(post("/api/finance/payments"), "{\"invoiceId\":\"%s\",\"amount\":25000,\"method\":\"CASH\"}".formatted(invoice), cashier, "tokoin")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.receiptNumber", startsWith("REC-")));
        send(post("/api/finance/payments"), "{\"invoiceId\":\"%s\",\"amount\":999999,\"method\":\"CASH\"}".formatted(invoice), cashier, "tokoin")
                .andExpect(status().isBadRequest());

        // Slip brought by the family, then the bank statement confirms it.
        send(post("/api/finance/slips"), "{\"invoiceId\":\"%s\",\"bank\":\"Ecobank\",\"reference\":\"BV-77 12\",\"amount\":60000,\"paidOn\":\"2026-11-03\"}"
                .formatted(invoice), cashier, "tokoin").andExpect(status().isCreated());
        String csv = "Date;Référence;Libellé;Montant\n03/11/2026;BV7712;VERSEMENT AGBEKO;60.000\n04/11/2026;XX1;FRAIS;-2500\n";
        send(post("/api/finance/bank-statements/text?bank=Ecobank"), csv, cashier, "tokoin").andExpect(status().isOk())
                .andExpect(jsonPath("$.import.added").value(1)).andExpect(jsonPath("$.match.confirmed").value(1));
        send(post("/api/finance/bank-statements/text?bank=Ecobank"), csv, cashier, "tokoin").andExpect(jsonPath("$.import.known").value(1));
        get("/api/finance/students/" + pupil + "/invoices", cashier, "tokoin").andExpect(jsonPath("$[0].paid").value(85000));

        // A fee decided mid-year goes onto existing invoices.
        String year = first(read(get("/api/school/years", cashier, "tokoin"), "$[*].id"));
        String level = first(read(get("/api/school/levels", cashier, "tokoin"), "$[?(@.name == '3e')].id"));
        send(post("/api/finance/fees"), "{\"yearId\":\"%s\",\"levelId\":\"%s\",\"name\":\"Frais d'examen BEPC\",\"amount\":7500,\"dueOn\":\"2027-03-01\",\"decisionRef\":\"CA du 12/02\"}"
                .formatted(year, level), cashier, "tokoin").andExpect(status().isCreated()).andExpect(jsonPath("$.invoicesUpdated", greaterThanOrEqualTo(6)));

        // Online payment by the parent of Kossi (sandbox provider approves).
        String kossi = first(read(get("/api/portal/children", parent, "tokoin"), "$[?(@.name == 'MENSAH Kossi')].id"));
        String kossiInvoice = first(read(get("/api/portal/children/" + kossi + "/invoices", parent, "tokoin")
                .andExpect(jsonPath("$[0].onlinePayment").value(true)), "$[*].id"));
        send(post("/api/portal/invoices/" + kossiInvoice + "/pay"), "{\"amount\":30000,\"phone\":\"+22891234567\"}", parent, "tokoin")
                .andExpect(status().isOk()).andExpect(jsonPath("$.redirectUrl", containsString("sandbox")));
        String paymentId = jdbc.queryForObject("select cast(id as varchar) from online_payments where purpose_id = ?", String.class, java.util.UUID.fromString(kossiInvoice));
        get("/api/portal/online-payments/" + paymentId, parent, "tokoin").andExpect(jsonPath("$.applied").value(true));
        get("/api/portal/online-payments/" + paymentId, parent, "tokoin").andExpect(jsonPath("$.applied").value(true));
        get("/api/portal/children/" + kossi + "/invoices", parent, "tokoin").andExpect(jsonPath("$[0].paid").value(30000));

        get("/api/finance/daily-report", cashier, "tokoin").andExpect(status().isOk()).andExpect(jsonPath("$.currency").value("XOF"))
                .andExpect(jsonPath("$.byMethod.CASH").value(25000));
        get("/api/finance/arrears?yearId=" + year + "&on=2027-05-01", cashier, "tokoin").andExpect(jsonPath("$", not(empty())));
    }

    @Test
    void universityJuryCountsCreditsWithCompensation() throws Exception {
        String director = login("direction.bujumbura@nanya.test");
        String ge1 = classId(director, "bujumbura", "GE L1");
        String year = first(read(get("/api/school/years", director, "bujumbura"), "$[*].id"));
        String s1 = first(read(get("/api/school/years/" + year + "/periods", director, "bujumbura"), "$[?(@.position == 1)].id"));
        var assignments = get("/api/academics/classes/" + ge1 + "/assignments", director, "bujumbura");
        String aline = first(read(get("/api/school/classes/" + ge1 + "/students", director, "bujumbura"), "$[?(@.firstName == 'Aline')].id"));
        // UE101 = Comptabilité (coef 2) 12 + Management (coef 1) 6 → 10.00 acquired; UE102 = Maths fi 8 → compensated (semester ≥ 10? (10*6+8*4)/10 = 9.2 → no)
        double[][] marks = {{12}, {6}, {8}};
        String[] subjects = {"Comptabilité générale", "Introduction au management", "Mathématiques financières"};
        for (int i = 0; i < 3; i++) {
            String a = first(read(assignments, "$[?(@.subject == '" + subjects[i] + "')].id"));
            String exam = read(send(post("/api/academics/assessments"), "{\"assignmentId\":\"%s\",\"periodId\":\"%s\",\"title\":\"Examen\"}".formatted(a, s1),
                    director, "bujumbura").andExpect(status().isCreated()), "$.id");
            send(put("/api/academics/assessments/" + exam + "/grades"), "[{\"studentId\":\"%s\",\"score\":%s}]".formatted(aline, marks[i][0]), director, "bujumbura")
                    .andExpect(status().isOk());
        }
        get("/api/university/classes/" + ge1 + "/jury?periodId=" + s1, director, "bujumbura").andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'NDAYISHIMIYE Aline')].average", contains(9.2)))
                .andExpect(jsonPath("$[?(@.name == 'NDAYISHIMIYE Aline')].creditsEarned", contains(6)))
                .andExpect(jsonPath("$[?(@.name == 'NDAYISHIMIYE Aline')].units[1].status", contains("FAILED")));
        send(post("/api/university/classes/" + ge1 + "/jury/close?periodId=" + s1), "", director, "bujumbura").andExpect(status().isOk());
        var pdf = get("/api/university/students/" + aline + "/transcript", director, "bujumbura").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");

        String tokoin = login("direction@nanya.test");
        get("/api/university/faculties", tokoin, "tokoin").andExpect(status().isForbidden());
    }

    @Test
    void applicantsPreRegisterOnlineThenGetEnrolled() throws Exception {
        var form = get("/api/public/tokoin/admissions", null, null).andExpect(status().isOk());
        String year = first(read(form, "$.years[*].id"));
        String level = first(read(form, "$.levels[?(@.name == '6e')].id"));
        String ref = read(send(post("/api/public/tokoin/admissions"), """
                {"yearId":"%s","levelId":"%s","firstName":"Sena","lastName":"Akakpo","guardianName":"Rita Akakpo","guardianPhone":"98 76 54 32"}
                """.formatted(year, level), null, null).andExpect(status().isCreated()).andExpect(jsonPath("$.reference", startsWith("ADM-"))), "$.reference");
        get("/api/public/tokoin/admissions/" + ref + "?contact=%2B22898765432", null, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED")).andExpect(jsonPath("$.level").value("6e"));
        get("/api/public/tokoin/admissions/" + ref + "?contact=90000000", null, null).andExpect(status().isNotFound());
        get("/api/public/nowhere/admissions", null, null).andExpect(status().isNotFound());

        String secretary = login("secretariat@nanya.test");
        String id = first(read(get("/api/school/admissions", secretary, "tokoin"), "$[?(@.firstName == 'Sena')].id"));
        send(post("/api/school/admissions/" + id + "/enrol"), "{\"classId\":\"%s\"}".formatted(classId(secretary, "tokoin", "3e A")), secretary, "tokoin")
                .andExpect(status().isBadRequest());
        send(put("/api/school/admissions/" + id), "{\"status\":\"ACCEPTED\"}", secretary, "tokoin").andExpect(status().isOk());
        get("/api/public/tokoin/admissions/" + ref + "?contact=98765432", null, null).andExpect(jsonPath("$.status").value("ACCEPTED"));
        send(post("/api/school/admissions/" + id + "/enrol"), "{\"classId\":\"%s\"}".formatted(classId(secretary, "tokoin", "3e A")), secretary, "tokoin")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ENROLLED"));
        assertThat(messagesTo("+22898765432", "admission")).isEqualTo(2);
    }

    @Test
    void familiesCreateTheirAccountWithTheCodeTheyReceiveBySms() throws Exception {
        send(post("/api/auth/signup/code"), "{\"phone\":\"90 22 33 44\"}", null, null).andExpect(status().isOk());
        send(post("/api/auth/signup/code"), "{\"phone\":\"99 99 99 99\"}", null, null).andExpect(status().isOk());
        assertThat(messagesTo("+22899999999", "signup")).isZero();
        String body = jdbc.queryForObject("select body from outbound_messages where recipient = '+22890223344' and kind = 'signup'", String.class);
        String code = body.replaceAll(".*est (\\d{6}).*", "$1");
        send(post("/api/auth/signup/verify"), "{\"phone\":\"90223344\",\"code\":\"000000\",\"name\":\"P. Agbeko\",\"password\":\"famille-2027\"}", null, null)
                .andExpect(status().isBadRequest());
        String token = read(send(post("/api/auth/signup/verify"), "{\"phone\":\"90223344\",\"code\":\"%s\",\"name\":\"P. Agbeko\",\"password\":\"famille-2027\"}"
                .formatted(code), null, null).andExpect(status().isOk()), "$.token");
        get("/api/portal/children", token, "tokoin").andExpect(jsonPath("$[*].name", contains("AGBEKO Yao")));
    }

    @Test
    void pupilsComeFromASpreadsheetAndAFileWithErrorsSavesNothing() throws Exception {
        String secretary = login("secretariat@nanya.test");
        String good = "Nom;Prénom;Sexe;Date de naissance;Classe;Parent;Téléphone parent\nTETE;Elom;M;12/03/2015;CM2 A;Kodjo Tete;90 99 88 77\n";
        String bad = good + "ATTI;Yawa;F;2015-01-01;CM9 Z;;\n";
        call(multipart("/api/school/import/students").file(new MockMultipartFile("file", "eleves.csv", "text/csv", bad.getBytes(java.nio.charset.StandardCharsets.UTF_8))), secretary, "tokoin")
                .andExpect(status().isOk()).andExpect(jsonPath("$.saved").value(false)).andExpect(jsonPath("$.errors[0]", containsString("CM9 Z")));
        get("/api/school/students?q=TETE", secretary, "tokoin").andExpect(jsonPath("$", hasSize(0)));
        call(multipart("/api/school/import/students").file(new MockMultipartFile("file", "eleves.csv", "text/csv", good.getBytes(java.nio.charset.StandardCharsets.UTF_8))), secretary, "tokoin")
                .andExpect(jsonPath("$.saved").value(true)).andExpect(jsonPath("$.created").value(1));
        get("/api/school/students?q=TETE", secretary, "tokoin").andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void theDashboardAndPersonalDataTools() throws Exception {
        String director = login("direction@nanya.test");
        get("/api/dashboard", director, "tokoin").andExpect(status().isOk()).andExpect(jsonPath("$.activeStudents", greaterThanOrEqualTo(7)));
        String secretary = login("secretariat@nanya.test");
        String id = read(send(post("/api/school/students"), "{\"firstName\":\"Temp\",\"lastName\":\"Effacer\"}", secretary, "tokoin")
                .andExpect(status().isCreated()), "$.student.id");
        get("/api/school/students/" + id + "/personal-data", secretary, "tokoin").andExpect(status().isForbidden());
        get("/api/school/students/" + id + "/personal-data", director, "tokoin").andExpect(jsonPath("$['élève'].nom").value("EFFACER"));
        send(post("/api/school/students/" + id + "/anonymize"), "", director, "tokoin").andExpect(status().isOk());
        get("/api/school/students/" + id, director, "tokoin").andExpect(jsonPath("$.student.firstName").value("Anonyme"));
    }
}
