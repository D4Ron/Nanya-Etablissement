package com.nanya.etablissement.nece;

import com.nanya.etablissement.academics.TeacherScope;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.certification.Certificate;
import com.nanya.etablissement.core.certification.Certificates;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.learning.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import static com.nanya.etablissement.core.common.Lookup.get;

/**
 * Nanya University: partner universities, certifying online programmes (courses + final
 * exam), certificates co-signed by the partner and verifiable by anyone, and the
 * freelancing space (missions and applications).
 */
@Tag(name = "NECE — Nanya University")
@RestController
@RequestMapping("/api/university-online")
@RequiredArgsConstructor
@Transactional
public class UniversityOnlineController {

    private final NeceRepos.Partners partners;
    private final NeceRepos.Programmes programmes;
    private final NeceRepos.ProgrammeEnrolments enrolments;
    private final NeceRepos.Missions missions;
    private final NeceRepos.Applications applications;
    private final LearningRepos.Courses courses;
    private final LearningRepos.Progress progress;
    private final LearningRepos.Attempts attempts;
    private final LearningRepos.Events events;
    private final LearningAccess access;
    private final Certificates certificates;

    public record PartnerRequest(@NotBlank String name, String countryCode, String city, String website, String signatoryName,
                                 String signatoryTitle, List<UUID> managerIds) {
    }

    public record ProgrammeRequest(UUID partnerId, @NotBlank String title, String description, String field, Integer durationWeeks,
                                   List<UUID> courseIds, UUID finalQuizId, boolean published) {
    }

    public record CourseStep(UUID courseId, String title, int percentDone) {
    }

    public record ProgrammeView(UUID id, String title, String description, String field, Integer durationWeeks, String partner,
                                boolean enrolled, List<CourseStep> courses, UUID finalQuizId, boolean finalPassed, String certificateNumber) {
    }

    public record MissionRequest(@NotBlank String title, String description, String skills, BigDecimal budget, String currency, LocalDate deadline) {
    }

    public record MissionView(UUID id, String title, String description, String skills, BigDecimal budget, String currency, LocalDate deadline,
                              MissionStatus status, long applications) {
    }

    public record ApplicationView(UUID id, UUID accountId, String message, BigDecimal proposedAmount, String status, Instant at) {
    }

    // ---- programmes ----

    @GetMapping("/programmes")
    public List<ProgrammeView> catalogue() {
        UUID me = AuthenticatedAccount.current().map(AuthenticatedAccount::id).orElse(null);
        return programmes.findByPublishedTrueOrderByTitle().stream().map(p -> view(p, me)).toList();
    }

    @GetMapping("/programmes/{id}")
    public ProgrammeView programme(@PathVariable UUID id) {
        return view(get(programmes, id, "Formation"), AuthenticatedAccount.require().id());
    }

    @PostMapping("/programmes/{id}/enrol")
    public ProgrammeView enrol(@PathVariable UUID id) {
        UUID me = AuthenticatedAccount.require().id();
        OnlineProgramme p = get(programmes, id, "Formation");
        access.require(access.canOpenProduct(me, Product.UNIVERSITY));
        enrolments.findByAccountIdAndProgrammeId(me, id).orElseGet(() -> {
            ProgrammeEnrolment e = new ProgrammeEnrolment();
            e.setAccountId(me);
            e.setProgramme(p);
            return enrolments.save(e);
        });
        return view(p, me);
    }

    @Operation(summary = "Obtenir le certificat : tous les cours terminés et l'examen final réussi")
    @PostMapping("/programmes/{id}/certificate")
    public Certificates.Verification certify(@PathVariable UUID id) {
        AuthenticatedAccount me = AuthenticatedAccount.require();
        OnlineProgramme p = get(programmes, id, "Formation");
        ProgrammeEnrolment e = enrolments.findByAccountIdAndProgrammeId(me.id(), id)
                .orElseThrow(() -> new BadRequestException("Inscrivez-vous d'abord à cette formation."));
        ProgrammeView v = view(p, me.id());
        if (v.courses().stream().anyMatch(c -> c.percentDone() < 100)) {
            throw new BadRequestException("Terminez tous les cours de la formation.");
        }
        if (p.getFinalQuizId() != null && !v.finalPassed()) {
            throw new BadRequestException("Réussissez l'examen final.");
        }
        PartnerUniversity partner = p.getPartner();
        Certificate c = certificates.issue(me.id(), me.name(), p.getTitle(), Product.UNIVERSITY.name(), p.getId(), null,
                partner == null ? null : partner.getId(), partner == null ? null : partner.getName());
        if (e.getCompletedAt() == null) {
            e.setCompletedAt(Instant.now());
            e.setCertificateNumber(c.getNumber());
            ProgressEvent ev = new ProgressEvent();
            ev.setAccountId(me.id());
            ev.setProduct(Product.UNIVERSITY);
            ev.setKind("CERTIFICATE");
            ev.setRefId(p.getId());
            ev.setLabel("Certificat : " + p.getTitle());
            events.save(ev);
        }
        return certificates.verify(c.getVerificationCode());
    }

    // ---- NECE editors and partners ----

    @PostMapping("/partners")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, UUID> partner(@Valid @RequestBody PartnerRequest r) {
        requireEditor();
        PartnerUniversity p = new PartnerUniversity();
        p.setName(r.name());
        p.setCountryCode(r.countryCode());
        p.setCity(r.city());
        p.setWebsite(r.website());
        p.setSignatoryName(r.signatoryName());
        p.setSignatoryTitle(r.signatoryTitle());
        p.setManagerIds(r.managerIds() == null ? null : String.join(",", r.managerIds().stream().map(UUID::toString).toList()));
        return Map.of("id", partners.save(p).getId());
    }

    @PostMapping("/programmes")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, UUID> createProgramme(@Valid @RequestBody ProgrammeRequest r) {
        PartnerUniversity partner = r.partnerId() == null ? null : get(partners, r.partnerId(), "Partenaire");
        if (!editor() && (partner == null || !partner.managedBy(AuthenticatedAccount.require().id()))) {
            throw new ForbiddenException("Réservé à l'équipe NECE et aux universités partenaires.");
        }
        OnlineProgramme p = new OnlineProgramme();
        p.setPartner(partner);
        p.setTitle(r.title());
        p.setDescription(r.description());
        p.setField(r.field());
        p.setDurationWeeks(r.durationWeeks());
        p.setCourseIds(r.courseIds() == null ? null : String.join(",", r.courseIds().stream().map(UUID::toString).toList()));
        p.setFinalQuizId(r.finalQuizId());
        p.setPublished(r.published());
        return Map.of("id", programmes.save(p).getId());
    }

    @Operation(summary = "Université partenaire : certificats à cosigner")
    @GetMapping("/partners/{partnerId}/certificates")
    public List<Certificates.Verification> toCoSign(@PathVariable UUID partnerId) {
        requireManager(partnerId);
        return certificates.awaitingCoSignature(partnerId).stream().map(c -> certificates.verify(c.getVerificationCode())).toList();
    }

    @PostMapping("/partners/{partnerId}/certificates/{number}/co-sign")
    public Certificates.Verification coSign(@PathVariable UUID partnerId, @PathVariable String number) {
        PartnerUniversity p = requireManager(partnerId);
        Certificate c = certificates.coSign(number, partnerId, p.getSignatoryName() == null ? p.getName() : p.getSignatoryName());
        return certificates.verify(c.getVerificationCode());
    }

    // ---- freelancing ----

    @GetMapping("/missions")
    public List<MissionView> missions() {
        return missions.findByStatusOrderByCreatedAtDesc(MissionStatus.OPEN).stream().map(this::view).toList();
    }

    @PostMapping("/missions")
    @ResponseStatus(HttpStatus.CREATED)
    public MissionView post(@Valid @RequestBody MissionRequest r) {
        if (!TeacherScope.can("ROLE_RECRUITER") && !TeacherScope.can("ROLE_PARTNER_UNIVERSITY") && !editor()) {
            throw new ForbiddenException("Réservé aux recruteurs, partenaires et à l'équipe NECE.");
        }
        FreelanceMission m = new FreelanceMission();
        m.setTitle(r.title());
        m.setDescription(r.description());
        m.setSkills(r.skills());
        m.setBudget(r.budget());
        m.setCurrency(r.currency());
        m.setDeadline(r.deadline());
        m.setPostedBy(AuthenticatedAccount.require().id());
        return view(missions.save(m));
    }

    @PostMapping("/missions/{id}/apply")
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationView apply(@PathVariable UUID id, @RequestBody Map<String, Object> body) {
        UUID me = AuthenticatedAccount.require().id();
        FreelanceMission m = get(missions, id, "Mission");
        if (m.getStatus() != MissionStatus.OPEN) {
            throw new BadRequestException("Cette mission n'est plus ouverte.");
        }
        if (applications.existsByMissionIdAndAccountId(id, me)) {
            throw new BadRequestException("Vous avez déjà postulé.");
        }
        MissionApplication a = new MissionApplication();
        a.setMission(m);
        a.setAccountId(me);
        a.setMessage(Objects.toString(body.get("message"), null));
        Object amount = body.get("proposedAmount");
        a.setProposedAmount(amount == null ? null : new BigDecimal(amount.toString()));
        return view(applications.save(a));
    }

    @GetMapping("/missions/{id}/applications")
    public List<ApplicationView> applicationsOf(@PathVariable UUID id) {
        ownMission(id);
        return applications.findByMissionIdOrderByCreatedAt(id).stream().map(this::view).toList();
    }

    @PostMapping("/missions/{id}/applications/{applicationId}/accept")
    public MissionView accept(@PathVariable UUID id, @PathVariable UUID applicationId) {
        FreelanceMission m = ownMission(id);
        MissionApplication chosen = get(applications, applicationId, "Candidature");
        if (!chosen.getMission().getId().equals(id)) {
            throw new BadRequestException("Candidature d'une autre mission.");
        }
        applications.findByMissionIdOrderByCreatedAt(id).forEach(a -> a.setStatus(a.getId().equals(applicationId) ? "ACCEPTED" : "DECLINED"));
        m.setStatus(MissionStatus.ASSIGNED);
        m.setAssignedTo(chosen.getAccountId());
        return view(m);
    }

    // ---- helpers ----

    private ProgrammeView view(OnlineProgramme p, UUID me) {
        List<CourseStep> steps = new ArrayList<>();
        if (p.getCourseIds() != null) {
            for (String s : p.getCourseIds().split(",")) {
                courses.findById(UUID.fromString(s.trim())).ifPresent(c -> {
                    int total = c.getLessons().size();
                    int done = me == null || total == 0 ? 0 : (int) (progress.countByAccountIdAndLessonCourseIdAndCompletedTrue(me, c.getId()) * 100 / total);
                    steps.add(new CourseStep(c.getId(), c.getTitle(), done));
                });
            }
        }
        var enrolment = me == null ? Optional.<ProgrammeEnrolment>empty() : enrolments.findByAccountIdAndProgrammeId(me, p.getId());
        boolean passed = me != null && p.getFinalQuizId() != null && attempts.findByAccountIdAndSubmittedAtIsNotNullOrderByStartedAtDesc(me).stream()
                .anyMatch(a -> a.getQuiz().getId().equals(p.getFinalQuizId()) && a.isPassed());
        return new ProgrammeView(p.getId(), p.getTitle(), p.getDescription(), p.getField(), p.getDurationWeeks(),
                p.getPartner() == null ? null : p.getPartner().getName(), enrolment.isPresent(), steps, p.getFinalQuizId(), passed,
                enrolment.map(ProgrammeEnrolment::getCertificateNumber).orElse(null));
    }

    private MissionView view(FreelanceMission m) {
        return new MissionView(m.getId(), m.getTitle(), m.getDescription(), m.getSkills(), m.getBudget(), m.getCurrency(), m.getDeadline(),
                m.getStatus(), m.getId() == null ? 0 : applications.findByMissionIdOrderByCreatedAt(m.getId()).size());
    }

    private ApplicationView view(MissionApplication a) {
        return new ApplicationView(a.getId(), a.getAccountId(), a.getMessage(), a.getProposedAmount(), a.getStatus(), a.getCreatedAt());
    }

    private FreelanceMission ownMission(UUID id) {
        FreelanceMission m = get(missions, id, "Mission");
        if (!m.getPostedBy().equals(AuthenticatedAccount.require().id()) && !editor()) {
            throw new ForbiddenException("Ce n'est pas votre mission.");
        }
        return m;
    }

    private PartnerUniversity requireManager(UUID partnerId) {
        PartnerUniversity p = get(partners, partnerId, "Partenaire");
        if (!editor() && !p.managedBy(AuthenticatedAccount.require().id())) {
            throw new ForbiddenException("Réservé aux gestionnaires de cette université partenaire.");
        }
        return p;
    }

    private static boolean editor() {
        return TeacherScope.can("ROLE_CONTENT_EDITOR") || TeacherScope.can("ROLE_SUPER_ADMIN");
    }

    private static void requireEditor() {
        if (!editor()) {
            throw new ForbiddenException("Réservé à l'équipe NECE.");
        }
    }
}
