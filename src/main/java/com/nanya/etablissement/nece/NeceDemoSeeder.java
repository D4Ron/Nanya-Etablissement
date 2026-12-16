package com.nanya.etablissement.nece;

import com.nanya.etablissement.commerce.CommerceRepos;
import com.nanya.etablissement.commerce.Offer;
import com.nanya.etablissement.commerce.OfferPrice;
import com.nanya.etablissement.core.identity.*;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import com.nanya.etablissement.learning.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Demo content for the four NECE platforms: catalogue and quizzes, a question bank and a mock
 * exam, an orientation test, a local language with vocabulary, a partner programme, offers
 * in Togo and Burundi, opportunities, and accounts for each platform role (password: password).
 */
@Slf4j
@Component
@Order(20)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "nanya.seed.demo", havingValue = "true")
public class NeceDemoSeeder implements ApplicationRunner {

    private final com.nanya.etablissement.core.org.Installation installation;
    private final AccountRepository accounts;
    private final MembershipRepository memberships;
    private final EstablishmentRepository establishments;
    private final PasswordEncoder encoder;
    private final LearningRepos.Subjects subjects;
    private final LearningRepos.Levels levels;
    private final LearningRepos.Courses courses;
    private final LearningRepos.Quizzes quizzes;
    private final LearningRepos.Questions questions;
    private final NeceRepos.Languages languages;
    private final NeceRepos.Vocabulary vocabulary;
    private final NeceRepos.Opportunities opportunities;
    private final NeceRepos.Partners partners;
    private final NeceRepos.Programmes programmes;
    private final NeceRepos.Missions missions;
    private final CommerceRepos.Offers offers;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!installation.learningPlatform() || subjects.count() > 0) {
            return;
        }
        Account editor = account("Équipe éditoriale NECE", "editeur@nanya.test", null, PlatformRole.CONTENT_EDITOR);
        account("Support NECE", "support@nanya.test", null, PlatformRole.SUPPORT);
        Account recruiter = account("Recrutement Démo SARL", "recruteur@nanya.test", null, PlatformRole.RECRUITER);
        Account partnerManager = account("Scolarité — Institut partenaire", "partenaire@nanya.test", null, PlatformRole.PARTNER_UNIVERSITY);
        account("Yao Agbeko", "apprenant@nanya.test", "+22890556677");
        Account pupil = account("Kossi Mensah", "kossi@nanya.test", null);
        establishments.findBySlug("tokoin").ifPresent(t -> memberships.save(new Membership(pupil, t, Role.STUDENT)));

        LearningSubject maths = subject("MATH", "Mathématiques", "#2563eb");
        LearningSubject french = subject("FR", "Français", "#b45309");
        LearningSubject culture = subject("CG", "Culture générale", "#047857");
        LearningSubject ewe = subject("EWE", "Èʋegbe", "#9333ea");
        LearningSubject management = subject("GEST", "Gestion", "#0f766e");

        LearningLevel third = level(Product.SCHOOL, "3E", "3e", 9);
        LearningLevel sixth = level(Product.SCHOOL, "6E", "6e", 6);
        LearningLevel a1 = level(Product.LANGUES, "A1", "A1 — Débutant", 1);
        level(Product.LANGUES, "A2", "A2 — Élémentaire", 2);
        LearningLevel contest = level(Product.SUCCESS, "CONC", "Concours", 1);
        LearningLevel cert = level(Product.UNIVERSITY, "CERT", "Certificat", 1);

        // ---- Nanya School ----
        Course equations = course(Product.SCHOOL, maths, third, "Mathématiques 3e — Équations", "Résoudre une équation du premier degré.", false, null, editor);
        lesson(equations, 1, "Qu'est-ce qu'une équation ?", "Une équation est une égalité avec une inconnue, souvent notée x. "
                + "Résoudre l'équation, c'est trouver la valeur de x qui rend l'égalité vraie.", "Résoudre 2x + 3 = 11", "Commence par enlever 3 des deux côtés.", "2x = 8, donc x = 4.");
        lesson(equations, 2, "Méthode de résolution", "On isole l'inconnue : on fait la même opération des deux côtés de l'égalité.",
                "Résoudre 5x − 7 = 3x + 9", "Regroupe les x d'un côté.", "2x = 16, donc x = 8.");
        Quiz q = quiz(equations, Product.SCHOOL, "Quiz — équations", QuizType.QUIZ, 15, 3, false, editor);
        single(q, "maths.equations", "Solution de x + 5 = 12 ?", "7", "5", "17");
        single(q, "maths.equations", "Solution de 3x = 21 ?", "7", "3", "18");
        shortAnswer(q, "maths.equations", "Solution de 2x − 4 = 10 ?", "7|x=7|x = 7");
        q.setPublished(true);
        Course phrase = course(Product.SCHOOL, french, sixth, "Français 6e — La phrase", "Reconnaître les types de phrases.", true, null, editor);
        lesson(phrase, 1, "Les types de phrases", "Déclarative, interrogative, exclamative, impérative.", null, null, null);

        // ---- Nanya Langues ----
        language("ee", "Èʋe", "Èʋegbe", true, "TG");
        language("kbp", "Kabiyè", "Kabɩyɛ", true, "TG");
        language("rn", "Kirundi", "Ikirundi", true, "BI");
        language("fr", "Français", "Français", false, null);
        language("en", "Anglais", "English", false, null);
        Course eweCourse = course(Product.LANGUES, ewe, a1, "Èʋegbe pour débutants", "Saluer, se présenter, compter.", false, "ee", editor);
        lesson(eweCourse, 1, "Les salutations", "Le matin on dit « Ŋdi », on répond « Ŋdi ». Pour demander comment ça va : « Èfɔ̀a? »", null, null, null);
        lesson(eweCourse, 2, "Les nombres de 1 à 5", "Ɖeka, eve, etɔ̃, ene, atɔ̃.", null, null, null);
        word("ee", "Ŋdi", "Bonjour (le matin)", "salutations");
        word("ee", "Akpe", "Merci", "salutations");
        word("ee", "Ɖeka", "Un", "nombres");
        word("ee", "Eve", "Deux", "nombres");
        Quiz levelTest = quiz(null, Product.LANGUES, "Test de niveau Èʋegbe A1", QuizType.LEVEL_TEST, 10, null, true, editor);
        levelTest.setPassPercent(60);
        single(levelTest, "ee.salutations", "« Akpe » veut dire :", "Merci", "Bonjour", "Au revoir");
        single(levelTest, "ee.nombres", "« Eve » veut dire :", "Deux", "Un", "Trois");
        single(levelTest, "ee.salutations", "Le matin, on salue par :", "Ŋdi", "Akpe", "Eve");
        levelTest.setPublished(true);

        // ---- Nanya Success: question bank, mock exam, orientation ----
        bank("concours.culture-generale", "Capitale du Burundi depuis 2019 (capitale politique) ?", "Gitega", "Bujumbura", "Ngozi");
        bank("concours.culture-generale", "Le Togo a obtenu son indépendance en :", "1960", "1958", "1962");
        bank("concours.culture-generale", "L'Union africaine a son siège à :", "Addis-Abeba", "Abuja", "Nairobi");
        bank("concours.maths", "25 % de 80 =", "20", "25", "16");
        bank("concours.maths", "Un prix passe de 50 à 60 : hausse de", "20 %", "10 %", "16 %");
        bank("concours.maths", "3² + 4² =", "25", "49", "14");
        bank("concours.francais", "Pluriel de « travail » (emploi) :", "travaux", "travails", "travauxs");
        bank("concours.francais", "« Ils ... partis hier. »", "sont", "ont", "étaient été");
        Quiz mock = quiz(null, Product.SUCCESS, "Examen blanc — concours administratifs", QuizType.MOCK_EXAM, 20, null, false, editor);
        mock.setDrawTopic("concours.");
        mock.setDrawCount(6);
        mock.setPublished(true);
        Quiz orientation = quiz(null, Product.SUCCESS, "Test d'orientation", QuizType.ORIENTATION, null, null, false, editor);
        orient(orientation, "Le samedi, tu préfères :", "R:Réparer un vélo", "I:Faire une expérience", "A:Dessiner ou jouer de la musique",
                "S:Aider un voisin", "E:Organiser une sortie", "C:Ranger et classer");
        orient(orientation, "Au lycée, la matière que tu aimes le plus :", "R:Technologie", "I:Sciences physiques", "A:Arts plastiques",
                "S:Éducation civique", "E:Économie", "C:Comptabilité");
        orient(orientation, "Plus tard, tu te vois :", "R:Sur un chantier", "I:Dans un laboratoire", "A:Dans un studio",
                "S:Dans une école ou un hôpital", "E:À la tête d'une entreprise", "C:Dans un bureau bien organisé");
        orientation.setPublished(true);
        opportunity("Stage — assistant comptable", OpportunityKind.INTERNSHIP, "Cabinet Démo", "TG", "Lomé", "comptabilite", "excel,comptabilite,rigueur", recruiter);
        opportunity("Développeur web junior", OpportunityKind.JOB, "Démo Digital", "TG", "Lomé", "informatique", "javascript,html,css", recruiter);
        opportunity("Bourse d'excellence — licence", OpportunityKind.SCHOLARSHIP, "Fondation Démo", "BI", "Bujumbura", null, null, recruiter);

        // ---- Nanya University ----
        PartnerUniversity partner = new PartnerUniversity();
        partner.setName("Institut partenaire (démo)");
        partner.setCountryCode("TG");
        partner.setCity("Lomé");
        partner.setSignatoryName("Le Directeur des études");
        partner.setSignatoryTitle("Directeur des études");
        partner.setManagerIds(partnerManager.getId().toString());
        partners.save(partner);
        Course project = course(Product.UNIVERSITY, management, cert, "Gestion de projet — fondamentaux", "Cadrer, planifier, suivre un projet.", false, null, editor);
        lesson(project, 1, "Cadrer un projet", "Objectifs, périmètre, parties prenantes.", null, null, null);
        lesson(project, 2, "Planifier", "Découpage en tâches, jalons, diagramme de Gantt.", null, null, null);
        Quiz finalExam = quiz(project, Product.UNIVERSITY, "Examen final — gestion de projet", QuizType.EXAM, 30, 2, false, editor);
        finalExam.setPassPercent(60);
        single(finalExam, "gestion.projet", "Un jalon est :", "Un point de contrôle daté", "Une tâche longue", "Un budget");
        single(finalExam, "gestion.projet", "Le diagramme de Gantt montre :", "Les tâches dans le temps", "Les coûts", "L'organigramme");
        finalExam.setPublished(true);
        OnlineProgramme programme = new OnlineProgramme();
        programme.setPartner(partner);
        programme.setTitle("Certificat en gestion de projet");
        programme.setDescription("Formation en ligne certifiante, cosignée par l'institut partenaire.");
        programme.setField("gestion");
        programme.setDurationWeeks(6);
        programme.setCourseIds(project.getId().toString());
        programme.setFinalQuizId(finalExam.getId());
        programme.setPublished(true);
        programmes.save(programme);
        FreelanceMission mission = new FreelanceMission();
        mission.setTitle("Saisie et mise en forme d'un rapport");
        mission.setDescription("Mettre en forme un rapport de 20 pages sous Word.");
        mission.setSkills("word,redaction");
        mission.setBudget(new BigDecimal("25000"));
        mission.setCurrency("XOF");
        mission.setPostedBy(recruiter.getId());
        mission.setDeadline(LocalDate.now().plusDays(20));
        missions.save(mission);

        // ---- Offers (Togo in FCFA, Burundi in FBu) ----
        offer("NECE-ESSAI", "Essai gratuit 7 jours", Offer.Audience.LEARNER, "SCHOOL,LANGUES,SUCCESS,UNIVERSITY", null, 1, 7, 0, 0);
        offer("SCHOOL-MOIS", "Nanya School — 1 mois", Offer.Audience.LEARNER, "SCHOOL", null, 1, 30, 2000, 6000);
        offer("LANGUES-MOIS", "Nanya Langues — 1 mois", Offer.Audience.LEARNER, "LANGUES", null, 1, 30, 2500, 7500);
        offer("SUCCESS-MOIS", "Nanya Success — 1 mois", Offer.Audience.LEARNER, "SUCCESS", null, 1, 30, 3000, 9000);
        offer("UNIV-TRIMESTRE", "Nanya University — 3 mois", Offer.Audience.LEARNER, "UNIVERSITY", null, 1, 90, 15000, 45000);
        offer("PACK-FAMILLE", "Pack famille School + Langues (3 enfants)", Offer.Audience.FAMILY, "SCHOOL,LANGUES", null, 3, 30, 5000, 15000);
        offer("ETAB-GESTION", "Établissement — gestion (1 an)", Offer.Audience.ESTABLISHMENT, null, "SCHOOL,ACADEMICS,FINANCE", 1, 365, 250000, 750000);
        offer("ETAB-NUMERIQUE", "Établissement — contenus et tuteur IA (1 an)", Offer.Audience.ESTABLISHMENT, null, "LEARNING,TUTOR", 1, 365, 150000, 450000);
        log.info("Contenus NECE de démonstration créés");
    }

    private Account account(String name, String email, String phone, PlatformRole... roles) {
        Account a = new Account(name, email, phone);
        a.setPasswordHash(encoder.encode("password"));
        a.getPlatformRoles().addAll(Set.of(roles));
        return accounts.save(a);
    }

    private LearningSubject subject(String code, String name, String color) {
        LearningSubject s = new LearningSubject();
        s.setCode(code);
        s.setName(name);
        s.setColor(color);
        return subjects.save(s);
    }

    private LearningLevel level(Product p, String code, String name, int position) {
        LearningLevel l = new LearningLevel();
        l.setProduct(p);
        l.setCode(code);
        l.setName(name);
        l.setPosition(position);
        return levels.save(l);
    }

    private Course course(Product p, LearningSubject s, LearningLevel l, String title, String description, boolean free, String language, Account author) {
        Course c = new Course();
        c.setProduct(p);
        c.setSubject(s);
        c.setLevel(l);
        c.setTitle(title);
        c.setDescription(description);
        c.setFree(free);
        c.setLanguageCode(language);
        c.setAuthorId(author.getId());
        c.setPublished(true);
        return courses.save(c);
    }

    private void lesson(Course c, int position, String title, String content, String exercise, String hint, String solution) {
        Lesson l = new Lesson();
        l.setCourse(c);
        l.setTitle(title);
        l.setContent(content);
        l.setPosition(position);
        l.setDurationMinutes(15);
        if (exercise != null) {
            Exercise e = new Exercise();
            e.setLesson(l);
            e.setTitle("Exercice");
            e.setStatement(exercise);
            e.setHint(hint);
            e.setSolution(solution);
            l.getExercises().add(e);
        }
        c.getLessons().add(l);
        courses.save(c);
    }

    private Quiz quiz(Course c, Product p, String title, QuizType type, Integer minutes, Integer attempts, boolean certifying, Account author) {
        Quiz q = new Quiz();
        q.setCourse(c);
        q.setProduct(p);
        q.setTitle(title);
        q.setType(type);
        q.setDurationMinutes(minutes);
        q.setMaxAttempts(attempts);
        q.setCertifying(certifying);
        q.setAuthorId(author.getId());
        return quizzes.save(q);
    }

    /** First answer is the right one. */
    private void single(Quiz quiz, String topic, String text, String right, String... wrong) {
        Question q = question(quiz.getProduct(), topic, text, QuestionType.SINGLE_CHOICE);
        q.setQuiz(quiz);
        q.setPosition(quiz.getQuestions().size() + 1);
        choices(q, right, wrong);
        quiz.getQuestions().add(q);
        questions.save(q);
    }

    private void shortAnswer(Quiz quiz, String topic, String text, String expected) {
        Question q = question(quiz.getProduct(), topic, text, QuestionType.SHORT_ANSWER);
        q.setQuiz(quiz);
        q.setPosition(quiz.getQuestions().size() + 1);
        q.setExpectedAnswer(expected);
        quiz.getQuestions().add(q);
        questions.save(q);
    }

    private void bank(String topic, String text, String right, String... wrong) {
        Question q = question(Product.SUCCESS, topic, text, QuestionType.SINGLE_CHOICE);
        choices(q, right, wrong);
        questions.save(q);
    }

    /** Answers as "R:text": the letter is the RIASEC dimension. */
    private void orient(Quiz quiz, String text, String... answers) {
        Question q = question(Product.SUCCESS, "orientation", text, QuestionType.SINGLE_CHOICE);
        q.setQuiz(quiz);
        q.setPosition(quiz.getQuestions().size() + 1);
        for (String a : answers) {
            Choice c = new Choice();
            c.setQuestion(q);
            c.setDimension(a.substring(0, 1));
            c.setText(a.substring(2));
            q.getChoices().add(c);
        }
        quiz.getQuestions().add(q);
        questions.save(q);
    }

    private Question question(Product p, String topic, String text, QuestionType type) {
        Question q = new Question();
        q.setProduct(p);
        q.setTopic(topic);
        q.setText(text);
        q.setType(type);
        return q;
    }

    private void choices(Question q, String right, String... wrong) {
        Choice c = new Choice();
        c.setQuestion(q);
        c.setText(right);
        c.setCorrect(true);
        q.getChoices().add(c);
        for (String w : wrong) {
            Choice x = new Choice();
            x.setQuestion(q);
            x.setText(w);
            q.getChoices().add(x);
        }
    }

    private void language(String code, String name, String nativeName, boolean local, String country) {
        Language l = new Language();
        l.setCode(code);
        l.setName(name);
        l.setNativeName(nativeName);
        l.setLocal(local);
        l.setCountryCode(country);
        languages.save(l);
    }

    private void word(String language, String term, String translation, String theme) {
        VocabularyItem v = new VocabularyItem();
        v.setLanguageCode(language);
        v.setTerm(term);
        v.setTranslation(translation);
        v.setTheme(theme);
        vocabulary.save(v);
    }

    private void opportunity(String title, OpportunityKind kind, String org, String country, String city, String field, String skills, Account by) {
        Opportunity o = new Opportunity();
        o.setTitle(title);
        o.setKind(kind);
        o.setOrganisation(org);
        o.setCountryCode(country);
        o.setCity(city);
        o.setField(field);
        o.setSkills(skills);
        o.setDeadline(LocalDate.now().plusDays(45));
        o.setPublishedBy(by.getId());
        opportunities.save(o);
    }

    private void offer(String code, String name, Offer.Audience audience, String products, String modules, int seats, int days, int xof, int bif) {
        Offer o = new Offer();
        o.setCode(code);
        o.setName(name);
        o.setAudience(audience);
        o.setProducts(products);
        o.setModules(modules);
        o.setSeats(seats);
        o.setDurationDays(days);
        for (var p : List.of(new Object[]{"TG", "XOF", xof}, new Object[]{"BI", "BIF", bif})) {
            OfferPrice price = new OfferPrice();
            price.setOffer(o);
            price.setCountryCode((String) p[0]);
            price.setCurrency((String) p[1]);
            price.setAmount(BigDecimal.valueOf((Integer) p[2]));
            o.getPrices().add(price);
        }
        offers.save(o);
    }
}
