package com.nanya.platform.core;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The four NECE platforms through the API: one account, offers, Mobile Money, quizzes, certificates. */
class NeceFlowTest extends ApiTest {

    /** A fresh learner for each test, signed up through the public endpoint. */
    private String newLearner(String name) throws Exception {
        String email = "l" + UUID.randomUUID().toString().substring(0, 8) + "@exemple.test";
        return read(send(post("/api/auth/signup/learner"), """
                {"name":"%s","email":"%s","password":"motdepasse1"}""".formatted(name, email), null, null)
                .andExpect(status().isOk()), "$.token");
    }

    private String courseId(String token, String product, String title) throws Exception {
        List<String> ids = JsonPath.read(get("/api/learning/" + product + "/courses", token, null).andReturn().getResponse().getContentAsString(),
                "$[?(@.title == '" + title + "')].id");
        return ids.get(0);
    }

    private String quizId(String token, String product, String title) throws Exception {
        List<String> ids = JsonPath.read(get("/api/learning/" + product + "/quizzes", token, null).andReturn().getResponse().getContentAsString(),
                "$[?(@.title == '" + title + "')].id");
        return ids.get(0);
    }

    private static String body(org.springframework.test.web.servlet.ResultActions r) throws Exception {
        return r.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private void buy(String token, String offer) throws Exception {
        String order = read(send(post("/api/commerce/orders"), """
                {"offerCode":"%s","countryCode":"TG","phone":"+22890001122"}""".formatted(offer), token, null)
                .andExpect(status().isCreated()), "$.id");
        get("/api/commerce/orders/" + order, token, null).andExpect(jsonPath("$.status").value("PAID"));
    }

    /** Answers every question of a started attempt with the choice whose text is in `right`, or the text for short answers. */
    private String answers(String started, List<String> right, String shortAnswer) {
        List<Map<String, Object>> questions = JsonPath.read(started, "$.questions");
        StringBuilder sb = new StringBuilder("[");
        for (Map<String, Object> q : questions) {
            if (sb.length() > 1) {
                sb.append(',');
            }
            if ("SHORT_ANSWER".equals(q.get("type"))) {
                sb.append("{\"questionId\":\"%s\",\"text\":\"%s\"}".formatted(q.get("id"), shortAnswer));
            } else {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> choices = (List<Map<String, Object>>) q.get("choices");
                String pick = choices.stream().filter(c -> right.contains(c.get("text"))).map(c -> (String) c.get("id")).findFirst()
                        .orElse((String) choices.get(0).get("id"));
                sb.append("{\"questionId\":\"%s\",\"choiceIds\":[\"%s\"]}".formatted(q.get("id"), pick));
            }
        }
        return sb.append(']').toString();
    }

    @Test
    void aNewLearnerSeesTheCatalogueButPaidLessonsStayLocked() throws Exception {
        String learner = newLearner("Afi Lawson");
        get("/api/learning/SCHOOL/courses", learner, null).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.title == 'Mathématiques 3e — Équations')].open").value(contains(false)))
                .andExpect(jsonPath("$[?(@.title == 'Français 6e — La phrase')].open").value(contains(true)));
        String course = courseId(learner, "SCHOOL", "Mathématiques 3e — Équations");
        String lesson = read(get("/api/learning/courses/" + course, learner, null), "$.lessons[0].id");
        get("/api/learning/lessons/" + lesson, learner, null).andExpect(status().isForbidden());
        get("/api/public/offers?country=BI", null, null).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == 'SCHOOL-MOIS')].price.currency").value(contains("BIF")));
    }

    @Test
    void aPupilOfASchoolWithTheLearningModuleOpensNanyaSchoolAndTakesAQuiz() throws Exception {
        String pupil = login("kossi@nanya.test");
        String course = courseId(pupil, "SCHOOL", "Mathématiques 3e — Équations");
        String view = get("/api/learning/courses/" + course, pupil, null).andExpect(jsonPath("$.course.open").value(true))
                .andReturn().getResponse().getContentAsString();
        String lesson = JsonPath.read(view, "$.lessons[0].id");
        String exercise = read(get("/api/learning/lessons/" + lesson, pupil, null).andExpect(status().isOk()), "$.exercises[0].id");
        get("/api/learning/exercises/" + exercise + "/solution", pupil, null).andExpect(jsonPath("$.solution", containsString("x = 4")));
        send(post("/api/learning/lessons/" + lesson + "/progress"), "", pupil, null).andExpect(jsonPath("$.percentDone").value(50));

        String quiz = JsonPath.read(view, "$.quizzes[0].id");
        String started = send(post("/api/learning/quizzes/" + quiz + "/attempts"), "", pupil, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.questions", hasSize(3))).andExpect(jsonPath("$.questions[0].choices[0].correct").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String attempt = JsonPath.read(started, "$.attemptId");
        send(post("/api/learning/attempts/" + attempt + "/submit"), answers(started, List.of("7"), "x = 7"), pupil, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.percent").value(100.0)).andExpect(jsonPath("$.passed").value(true));

        get("/api/learning/me/history", pupil, null).andExpect(jsonPath("$[*].kind", hasItems("QUIZ", "LESSON_DONE")));
    }

    @Test
    void buyingNanyaLanguesByMobileMoneyOpensItAndALevelTestGivesAVerifiableCertificate() throws Exception {
        String learner = newLearner("Edem Kpodar");
        String course = courseId(learner, "LANGUES", "Èʋegbe pour débutants");
        get("/api/learning/courses/" + course, learner, null).andExpect(jsonPath("$.course.open").value(false));

        buy(learner, "LANGUES-MOIS");
        get("/api/commerce/subscriptions", learner, null).andExpect(jsonPath("$[0].products", hasItem("LANGUES")))
                .andExpect(jsonPath("$[0].daysLeft").value(greaterThanOrEqualTo(29)));
        get("/api/learning/courses/" + course, learner, null).andExpect(jsonPath("$.course.open").value(true));
        get("/api/langues/languages", learner, null).andExpect(jsonPath("$[*].nativeName", hasItems("Èʋegbe", "Ikirundi")));

        String test = quizId(learner, "LANGUES", "Test de niveau Èʋegbe A1");
        String started = body(send(post("/api/learning/quizzes/" + test + "/attempts"), "", learner, null));
        String attempt = JsonPath.read(started, "$.attemptId");
        String code = read(send(post("/api/learning/attempts/" + attempt + "/submit"), answers(started, List.of("Merci", "Deux", "Ŋdi"), ""), learner, null)
                .andExpect(jsonPath("$.passed").value(true)), "$.certificateCode");

        get("/api/public/certificates/" + code, null, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true)).andExpect(jsonPath("$.holderName").value("Edem Kpodar"));
        get("/api/public/certificates/NOPE123456", null, null).andExpect(status().isNotFound());

        MockMultipartFile audio = new MockMultipartFile("file", "akpe.webm", "audio/webm", new byte[]{1, 2, 3, 4});
        call(multipart("/api/langues/recordings").file(audio).param("languageCode", "ee"), learner, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.score").doesNotExist());
        String editor = login("editeur@nanya.test");
        String rec = read(get("/api/langues/review", editor, null), "$[0].id");
        send(post("/api/langues/review/" + rec + "?score=80&feedback=Bien"), "", editor, null).andExpect(jsonPath("$.score").value(80.0));
        get("/api/langues/review", learner, null).andExpect(status().isForbidden());
    }

    @Test
    void aTimedMockExamDrawsFromTheBankAndFeedsAnalysisAndARevisionPlan() throws Exception {
        String learner = newLearner("Sena Adjovi");
        String mock = quizId(learner, "SUCCESS", "Examen blanc — concours administratifs");
        send(post("/api/learning/quizzes/" + mock + "/attempts"), "", learner, null).andExpect(status().isForbidden());

        buy(learner, "NECE-ESSAI");
        String started = send(post("/api/learning/quizzes/" + mock + "/attempts"), "", learner, null)
                .andExpect(jsonPath("$.questions", hasSize(6))).andExpect(jsonPath("$.deadline").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String attempt = JsonPath.read(started, "$.attemptId");
        send(post("/api/learning/attempts/" + attempt + "/submit"), "[]", learner, null).andExpect(jsonPath("$.score").value(0.0));

        get("/api/success/analysis", learner, null).andExpect(jsonPath("$[0].topic", startsWith("concours.")))
                .andExpect(jsonPath("$[0].percent").value(0.0));
        send(post("/api/success/plans"), """
                {"title":"Concours de mars","examDate":"%s"}""".formatted(LocalDate.now().plusDays(11)), learner, null)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.days", hasSize(10)));
    }

    @Test
    void theOrientationTestGivesAProfileThatRanksOpportunitiesAndRecruitersSeeOnlyVisibleProfiles() throws Exception {
        String learner = newLearner("Komi Atsu");
        String test = JsonPath.<List<String>>read(get("/api/learning/SUCCESS/quizzes", learner, null).andReturn().getResponse()
                .getContentAsString(), "$[?(@.type == 'ORIENTATION')].id").get(0);
        String started = body(send(post("/api/learning/quizzes/" + test + "/attempts"), "", learner, null));
        String attempt = JsonPath.read(started, "$.attemptId");
        send(post("/api/learning/attempts/" + attempt + "/submit"),
                answers(started, List.of("Faire une expérience", "Sciences physiques", "Dans un laboratoire"), ""), learner, null)
                .andExpect(jsonPath("$.breakdown.I").value(3));
        send(put("/api/success/profile"), """
                {"headline":"Bachelier série C","field":"Informatique","skills":"JavaScript, HTML","countryCode":"TG","visibleToRecruiters":false}""",
                learner, null).andExpect(status().isOk());
        get("/api/success/orientation", learner, null).andExpect(jsonPath("$.code", startsWith("I")))
                .andExpect(jsonPath("$.suggestedFields", hasItem("informatique")));
        get("/api/success/opportunities", learner, null).andExpect(jsonPath("$[0].title").value("Développeur web junior"))
                .andExpect(jsonPath("$[0].match").value(73));

        String recruiter = login("recruteur@nanya.test");
        get("/api/success/candidates?field=informatique", recruiter, null).andExpect(jsonPath("$", hasSize(0)));
        send(put("/api/success/profile"), """
                {"headline":"Bachelier série C","field":"informatique","skills":"javascript,html","countryCode":"TG","visibleToRecruiters":true}""",
                learner, null);
        get("/api/success/candidates?field=informatique", recruiter, null).andExpect(jsonPath("$", hasSize(1)));
        get("/api/success/candidates", learner, null).andExpect(status().isForbidden());
    }

    @Test
    void aPartnerProgrammeEndsInACertificateThePartnerCoSigns() throws Exception {
        String learner = newLearner("Divine Iradukunda");
        buy(learner, "UNIV-TRIMESTRE");
        String programme = read(get("/api/university-online/programmes", learner, null), "$[0].id");
        send(post("/api/university-online/programmes/" + programme + "/enrol"), "", learner, null)
                .andExpect(jsonPath("$.enrolled").value(true)).andExpect(jsonPath("$.partner").value("Institut partenaire (démo)"));
        send(post("/api/university-online/programmes/" + programme + "/certificate"), "", learner, null).andExpect(status().isBadRequest());

        String course = read(get("/api/university-online/programmes/" + programme, learner, null), "$.courses[0].courseId");
        List<String> lessons = JsonPath.read(get("/api/learning/courses/" + course, learner, null).andReturn().getResponse().getContentAsString(), "$.lessons[*].id");
        for (String lesson : lessons) {
            send(post("/api/learning/lessons/" + lesson + "/progress"), "", learner, null);
        }
        String exam = read(get("/api/university-online/programmes/" + programme, learner, null), "$.finalQuizId");
        String started = body(send(post("/api/learning/quizzes/" + exam + "/attempts"), "", learner, null));
        String attempt = JsonPath.read(started, "$.attemptId");
        send(post("/api/learning/attempts/" + attempt + "/submit"), answers(started, List.of("Un point de contrôle daté", "Les tâches dans le temps"), ""),
                learner, null).andExpect(jsonPath("$.passed").value(true));
        String number = read(send(post("/api/university-online/programmes/" + programme + "/certificate"), "", learner, null)
                .andExpect(jsonPath("$.coSigned").value(false)), "$.number");

        String partnerToken = login("partenaire@nanya.test");
        String partner = read(get("/api/university-online/programmes/" + programme, learner, null), "$.id");
        String partnerId = jdbcPartner();
        get("/api/university-online/partners/" + partnerId + "/certificates", partnerToken, null).andExpect(jsonPath("$[*].number", hasItem(number)));
        send(post("/api/university-online/partners/" + partnerId + "/certificates/" + number + "/co-sign"), "", partnerToken, null)
                .andExpect(jsonPath("$.coSigned").value(true));
        get("/api/university-online/partners/" + partnerId + "/certificates", learner, null).andExpect(status().isForbidden());
        assertThat(partner).isEqualTo(programme);
        get("/api/learning/me/history", learner, null).andExpect(jsonPath("$[*].kind", hasItem("CERTIFICATE")));
    }

    @Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbc;

    private String jdbcPartner() {
        return jdbc.queryForObject("select id from partner_universities", String.class);
    }

    @Test
    void aParentFollowsAChildAndBuysForThem() throws Exception {
        String child = newLearner("Yawa Mensah");
        String childEmail = read(get("/api/me", child, null), "$.email");
        String parent = newLearner("Ama Mensah");
        String code = read(send(post("/api/family/links?learner=" + childEmail), "", parent, null), "$.code");
        String childId = read(get("/api/me", child, null), "$.id");
        send(post("/api/commerce/orders"), """
                {"offerCode":"SCHOOL-MOIS","countryCode":"TG","beneficiaryAccountId":"%s"}""".formatted(childId), parent, null)
                .andExpect(status().isForbidden());
        send(post("/api/family/links/confirm?code=000000x"), "", child, null).andExpect(status().isBadRequest());
        send(post("/api/family/links/confirm?code=" + code), "", child, null).andExpect(jsonPath("$.confirmed").value(true));
        String order = read(send(post("/api/commerce/orders"), """
                {"offerCode":"SCHOOL-MOIS","countryCode":"TG","beneficiaryAccountId":"%s"}""".formatted(childId), parent, null)
                .andExpect(status().isCreated()), "$.id");
        get("/api/commerce/orders/" + order, parent, null).andExpect(jsonPath("$.status").value("PAID"));
        get("/api/commerce/subscriptions", child, null).andExpect(jsonPath("$", hasSize(1)));
        get("/api/family/learners/" + childId + "/history", parent, null).andExpect(status().isOk());
        get("/api/family/learners/" + childId + "/history", newLearner("Inconnu"), null).andExpect(status().isForbidden());
    }

    @Test
    void anEstablishmentBuysModulesAndTheyAreSwitchedOn() throws Exception {
        String director = login("direction.bujumbura@nanya.test");
        String id = read(get("/api/establishments/current", director, "bujumbura"), "$.id");
        get("/api/establishments/current", director, "bujumbura").andExpect(jsonPath("$.modules", not(hasItem("LEARNING"))));
        String order = read(send(post("/api/commerce/orders"), """
                {"offerCode":"ETAB-NUMERIQUE","countryCode":"BI","establishmentId":"%s"}""".formatted(id), director, null)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.currency").value("BIF")), "$.id");
        get("/api/commerce/orders/" + order, director, null).andExpect(jsonPath("$.status").value("PAID"));
        get("/api/establishments/current", director, "bujumbura").andExpect(jsonPath("$.modules", hasItems("LEARNING", "TUTOR")));
        String teacher = newLearner("Pas directeur");
        send(post("/api/commerce/orders"), """
                {"offerCode":"ETAB-NUMERIQUE","countryCode":"BI","establishmentId":"%s"}""".formatted(id), teacher, null)
                .andExpect(status().isForbidden());
    }

    @Test
    void theTutorAnswersPolitelyWhenNoAiIsConfiguredAndSupportAnswersTickets() throws Exception {
        String pupil = login("kossi@nanya.test");
        String conversation = read(send(post("/api/tutor/conversations"), "{\"product\":\"SCHOOL\"}", pupil, null), "$.id");
        send(post("/api/tutor/conversations/" + conversation + "/messages"), "{\"text\":\"Comment résoudre 2x = 8 ?\"}", pupil, null)
                .andExpect(jsonPath("$.aiAvailable").value(false)).andExpect(jsonPath("$.messages", hasSize(2)))
                .andExpect(jsonPath("$.messages[1].role").value("ASSISTANT"));
        String other = newLearner("Curieux");
        get("/api/tutor/conversations/" + conversation, other, null).andExpect(status().isForbidden());

        String ticket = read(send(post("/api/support/tickets"), "{\"subject\":\"Paiement non reçu\",\"category\":\"PAYMENT\",\"body\":\"J'ai payé hier.\"}",
                pupil, null).andExpect(status().isCreated()), "$.id");
        String support = login("support@nanya.test");
        get("/api/support/queue", support, null).andExpect(jsonPath("$[*].id", hasItem(ticket)));
        send(post("/api/support/tickets/" + ticket + "/messages"), "{\"body\":\"C'est réglé.\"}", support, null)
                .andExpect(jsonPath("$.status").value("ANSWERED"));
        get("/api/support/tickets/" + ticket, other, null).andExpect(status().isForbidden());
    }
}
