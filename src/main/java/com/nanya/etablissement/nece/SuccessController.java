package com.nanya.etablissement.nece;

import com.nanya.etablissement.academics.TeacherScope;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.learning.Attempt;
import com.nanya.etablissement.learning.LearningAccess;
import com.nanya.etablissement.learning.LearningRepos;
import com.nanya.etablissement.learning.Product;
import com.nanya.etablissement.learning.QuizType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Nanya Success: orientation (RIASEC profile from the orientation test), results analysis by
 * topic, revision plans before an exam, opportunities matched to the learner, and the
 * candidate profile recruiters can search when the learner allows it.
 */
@Tag(name = "NECE — Nanya Success")
@RestController
@RequestMapping("/api/success")
@RequiredArgsConstructor
@Transactional
public class SuccessController {

    /** RIASEC dimension: label and the fields it points to (keys used by opportunities). */
    static final Map<String, Map.Entry<String, List<String>>> DIMENSIONS = new LinkedHashMap<>();

    static {
        DIMENSIONS.put("R", Map.entry("Réaliste — concret, technique", List.of("genie", "agriculture", "industrie")));
        DIMENSIONS.put("I", Map.entry("Investigateur — analyse, sciences", List.of("informatique", "sciences", "sante")));
        DIMENSIONS.put("A", Map.entry("Artistique — création, expression", List.of("communication", "arts", "architecture")));
        DIMENSIONS.put("S", Map.entry("Social — aider, enseigner", List.of("enseignement", "sante", "social")));
        DIMENSIONS.put("E", Map.entry("Entreprenant — convaincre, diriger", List.of("gestion", "commerce", "droit")));
        DIMENSIONS.put("C", Map.entry("Conventionnel — organiser, chiffrer", List.of("comptabilite", "finance", "administration")));
    }

    private final LearningRepos.Attempts attempts;
    private final NeceRepos.Opportunities opportunities;
    private final NeceRepos.Candidates candidates;
    private final NeceRepos.Plans plans;
    private final LearningAccess access;
    private final ObjectMapper json;

    public record Orientation(String code, List<Map<String, Object>> dimensions, List<String> suggestedFields) {
    }

    public record TopicResult(String topic, int right, int total, double percent) {
    }

    public record PlanRequest(@NotBlank String title, @NotNull LocalDate examDate, Product product) {
    }

    public record PlanDay(LocalDate day, String topic, Double accuracy) {
    }

    public record PlanView(UUID id, String title, LocalDate examDate, List<PlanDay> days) {
    }

    public record OpportunityRequest(@NotBlank String title, OpportunityKind kind, String organisation, String countryCode, String city,
                                     String field, String skills, String description, LocalDate deadline, String url) {
    }

    public record OpportunityView(UUID id, String title, OpportunityKind kind, String organisation, String countryCode, String city, String field,
                                  String skills, String description, LocalDate deadline, String url, int match) {
    }

    public record ProfileRequest(String headline, String field, String skills, String countryCode, String city, String cvUrl,
                                 boolean visibleToRecruiters) {
    }

    public record ProfileView(UUID accountId, String headline, String field, String skills, String countryCode, String city, String cvUrl,
                              String orientationCode, boolean visibleToRecruiters) {
        static ProfileView of(CandidateProfile p) {
            return new ProfileView(p.getAccountId(), p.getHeadline(), p.getField(), p.getSkills(), p.getCountryCode(), p.getCity(), p.getCvUrl(),
                    p.getOrientationCode(), p.isVisibleToRecruiters());
        }
    }

    @Operation(summary = "Profil d'orientation (RIASEC) à partir du dernier test d'orientation")
    @GetMapping("/orientation")
    public Orientation orientation() {
        UUID me = AuthenticatedAccount.require().id();
        Attempt last = attempts.findByAccountIdAndSubmittedAtIsNotNullOrderByStartedAtDesc(me).stream()
                .filter(a -> a.getQuiz().getType() == QuizType.ORIENTATION).findFirst()
                .orElseThrow(() -> new BadRequestException("Passez d'abord le test d'orientation."));
        Map<String, Integer> counts = json.readValue(last.getBreakdown(), new TypeReference<Map<String, Integer>>() {
        });
        List<Map.Entry<String, Integer>> ranked = counts.entrySet().stream().filter(e -> DIMENSIONS.containsKey(e.getKey()))
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).toList();
        String code = ranked.stream().limit(3).map(Map.Entry::getKey).collect(Collectors.joining());
        List<Map<String, Object>> dims = ranked.stream().map(e -> Map.<String, Object>of("dimension", e.getKey(), "label",
                DIMENSIONS.get(e.getKey()).getKey(), "score", e.getValue())).toList();
        List<String> fields = ranked.stream().limit(2).flatMap(e -> DIMENSIONS.get(e.getKey()).getValue().stream()).distinct().toList();
        candidates.findByAccountId(me).ifPresent(p -> p.setOrientationCode(code));
        return new Orientation(code, dims, fields);
    }

    @Operation(summary = "Analyse des résultats par thème (du plus faible au plus fort)")
    @GetMapping("/analysis")
    public List<TopicResult> analysis(@RequestParam(defaultValue = "SUCCESS") Product product) {
        return topics(AuthenticatedAccount.require().id(), product);
    }

    List<TopicResult> topics(UUID account, Product product) {
        Map<String, int[]> sums = new TreeMap<>();
        for (Attempt a : attempts.findByAccountIdAndSubmittedAtIsNotNullOrderByStartedAtDesc(account)) {
            if (a.getQuiz().getProduct() != product || a.getQuiz().getType() == QuizType.ORIENTATION || a.getBreakdown() == null) {
                continue;
            }
            Map<String, List<Integer>> b = json.readValue(a.getBreakdown(), new TypeReference<Map<String, List<Integer>>>() {
            });
            b.forEach((topic, rt) -> {
                int[] s = sums.computeIfAbsent(topic, k -> new int[2]);
                s[0] += rt.get(0);
                s[1] += rt.get(1);
            });
        }
        return sums.entrySet().stream().map(e -> new TopicResult(e.getKey(), e.getValue()[0], e.getValue()[1],
                        e.getValue()[1] == 0 ? 0 : Math.round(e.getValue()[0] * 1000.0 / e.getValue()[1]) / 10.0))
                .sorted(Comparator.comparingDouble(TopicResult::percent)).toList();
    }

    @Operation(summary = "Plan de révision jusqu'à l'examen : les thèmes les plus faibles d'abord")
    @PostMapping("/plans")
    @ResponseStatus(HttpStatus.CREATED)
    public PlanView plan(@Valid @RequestBody PlanRequest r) {
        UUID me = AuthenticatedAccount.require().id();
        Product product = r.product() == null ? Product.SUCCESS : r.product();
        access.require(access.canOpenProduct(me, product));
        LocalDate start = LocalDate.now().plusDays(1);
        long n = Math.min(60, ChronoUnit.DAYS.between(start, r.examDate()));
        if (n < 1) {
            throw new BadRequestException("L'examen doit être dans au moins deux jours.");
        }
        List<TopicResult> weak = topics(me, product);
        if (weak.isEmpty()) {
            throw new BadRequestException("Faites d'abord quelques examens blancs : le plan part de vos résultats.");
        }
        List<PlanDay> days = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            // Weakest topics come back more often: cycle through the weaker half twice as much.
            int half = Math.max(1, (weak.size() + 1) / 2);
            TopicResult t = i % 3 == 2 ? weak.get((i / 3) % weak.size()) : weak.get(i % half);
            days.add(new PlanDay(start.plusDays(i), t.topic(), t.percent()));
        }
        RevisionPlan p = new RevisionPlan();
        p.setAccountId(me);
        p.setTitle(r.title());
        p.setExamDate(r.examDate());
        p.setDays(json.writeValueAsString(days));
        plans.save(p);
        return new PlanView(p.getId(), p.getTitle(), p.getExamDate(), days);
    }

    @GetMapping("/plans")
    public List<PlanView> myPlans() {
        return plans.findByAccountIdOrderByCreatedAtDesc(AuthenticatedAccount.require().id()).stream().map(p -> new PlanView(p.getId(), p.getTitle(),
                p.getExamDate(), json.readValue(p.getDays(), new TypeReference<List<PlanDay>>() {
                }))).toList();
    }

    @Operation(summary = "Opportunités (emplois, stages, bourses, concours), triées par adéquation avec mon profil")
    @GetMapping("/opportunities")
    public List<OpportunityView> opportunities(@RequestParam(required = false) OpportunityKind kind, @RequestParam(required = false) String country) {
        CandidateProfile me = AuthenticatedAccount.current().flatMap(a -> candidates.findByAccountId(a.id())).orElse(null);
        LocalDate today = LocalDate.now();
        return opportunities.findByPublishedTrueOrderByDeadlineAsc().stream()
                .filter(o -> o.getDeadline() == null || !o.getDeadline().isBefore(today))
                .filter(o -> kind == null || o.getKind() == kind).filter(o -> country == null || country.equals(o.getCountryCode()))
                .map(o -> view(o, match(me, o))).sorted(Comparator.comparingInt(OpportunityView::match).reversed()).toList();
    }

    @PostMapping("/opportunities")
    @ResponseStatus(HttpStatus.CREATED)
    public OpportunityView publish(@Valid @RequestBody OpportunityRequest r) {
        if (!TeacherScope.can("ROLE_RECRUITER") && !TeacherScope.can("ROLE_CONTENT_EDITOR") && !TeacherScope.can("ROLE_SUPER_ADMIN")) {
            throw new ForbiddenException("Réservé aux recruteurs et à l'équipe NECE.");
        }
        Opportunity o = new Opportunity();
        o.setTitle(r.title());
        o.setKind(r.kind() == null ? OpportunityKind.JOB : r.kind());
        o.setOrganisation(r.organisation());
        o.setCountryCode(r.countryCode());
        o.setCity(r.city());
        o.setField(norm(r.field()));
        o.setSkills(r.skills());
        o.setDescription(r.description());
        o.setDeadline(r.deadline());
        o.setUrl(r.url());
        o.setPublishedBy(AuthenticatedAccount.require().id());
        return view(opportunities.save(o), 0);
    }

    @GetMapping("/profile")
    public ProfileView profile() {
        UUID me = AuthenticatedAccount.require().id();
        return ProfileView.of(candidates.findByAccountId(me).orElseGet(() -> {
            CandidateProfile p = new CandidateProfile();
            p.setAccountId(me);
            return p;
        }));
    }

    @PutMapping("/profile")
    public ProfileView saveProfile(@RequestBody ProfileRequest r) {
        UUID me = AuthenticatedAccount.require().id();
        CandidateProfile p = candidates.findByAccountId(me).orElseGet(() -> {
            CandidateProfile n = new CandidateProfile();
            n.setAccountId(me);
            return n;
        });
        p.setHeadline(r.headline());
        p.setField(norm(r.field()));
        p.setSkills(r.skills());
        p.setCountryCode(r.countryCode());
        p.setCity(r.city());
        p.setCvUrl(r.cvUrl());
        p.setVisibleToRecruiters(r.visibleToRecruiters());
        return ProfileView.of(candidates.save(p));
    }

    @Operation(summary = "Recruteurs : profils visibles, filtrés par domaine ou compétence")
    @GetMapping("/candidates")
    public List<ProfileView> search(@RequestParam(required = false) String field, @RequestParam(required = false) String skill) {
        if (!TeacherScope.can("ROLE_RECRUITER") && !TeacherScope.can("ROLE_SUPER_ADMIN")) {
            throw new ForbiddenException("Réservé aux recruteurs.");
        }
        String f = norm(field);
        String s = norm(skill);
        return candidates.findByVisibleToRecruitersTrue().stream().filter(p -> f == null || f.equals(p.getField()))
                .filter(p -> s == null || words(p.getSkills()).contains(s)).map(ProfileView::of).toList();
    }

    /** 0-100: skills in common, same field, field suggested by the orientation code, same country. */
    static int match(CandidateProfile me, Opportunity o) {
        if (me == null) {
            return 0;
        }
        int score = 0;
        Set<String> wanted = words(o.getSkills());
        if (!wanted.isEmpty()) {
            Set<String> have = words(me.getSkills());
            score += (int) (50.0 * wanted.stream().filter(have::contains).count() / wanted.size());
        }
        if (o.getField() != null && o.getField().equals(me.getField())) {
            score += 25;
        } else if (o.getField() != null && me.getOrientationCode() != null && me.getOrientationCode().chars().limit(2)
                .anyMatch(c -> DIMENSIONS.getOrDefault(String.valueOf((char) c), Map.entry("", List.of())).getValue().contains(o.getField()))) {
            score += 15;
        }
        if (o.getCountryCode() != null && o.getCountryCode().equals(me.getCountryCode())) {
            score += 15;
        }
        return Math.min(100, score + (o.getField() == null && wanted.isEmpty() ? 10 : 0));
    }

    static Set<String> words(String csv) {
        Set<String> out = new HashSet<>();
        if (csv != null) {
            for (String w : csv.split(",")) {
                String n = norm(w);
                if (n != null) {
                    out.add(n);
                }
            }
        }
        return out;
    }

    static String norm(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        return Normalizer.normalize(s.trim().toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private static OpportunityView view(Opportunity o, int match) {
        return new OpportunityView(o.getId(), o.getTitle(), o.getKind(), o.getOrganisation(), o.getCountryCode(), o.getCity(), o.getField(),
                o.getSkills(), o.getDescription(), o.getDeadline(), o.getUrl(), match);
    }
}
