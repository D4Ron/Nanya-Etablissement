package com.nanya.etablissement.school;

import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.notify.Notifier;
import com.nanya.etablissement.core.numbering.DocumentNumbers;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.core.tenancy.TenantContext;
import com.nanya.etablissement.school.Repositories.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.nanya.etablissement.core.common.Lookup.get;

/**
 * Admissions: applications typed at the office or sent from the public pre-registration
 * page (PublicController), test, decision, then enrolment in one step.
 */
@Tag(name = "Admissions")
@RestController
@RequestMapping("/api/school/admissions")
@RequiresModule(ModuleKey.SCHOOL)
@RequiredArgsConstructor
@Transactional
public class AdmissionController {

    private final Admissions admissions;
    private final Years years;
    private final Levels levels;
    private final Classes classes;
    private final RequiredDocuments documents;
    private final DocumentNumbers numbers;
    private final SchoolService school;
    private final Notifier notifier;

    public record ApplicationRequest(@NotNull UUID yearId, @NotNull UUID levelId, UUID programmeId, @NotBlank String firstName,
                                     @NotBlank String lastName, String gender, LocalDate birthDate, String previousSchool,
                                     String guardianName, String guardianPhone, String guardianEmail, String applicantPhone,
                                     String applicantEmail, String notes) {
    }

    public record ApplicationDto(UUID id, String reference, String firstName, String lastName, String levelName, UUID programmeId,
                                 AdmissionStatus status, LocalDate testOn, BigDecimal testScore, String guardianName, String guardianPhone,
                                 boolean online, Set<UUID> documentsReceived, UUID studentId) {
        static ApplicationDto from(AdmissionApplication a) {
            Set<UUID> docs = new HashSet<>();
            a.getDocumentsReceived().forEach(d -> docs.add(d.getId()));
            return new ApplicationDto(a.getId(), a.getReference(), a.getFirstName(), a.getLastName(), a.getLevel().getName(),
                    a.getProgrammeId(), a.getStatus(), a.getTestOn(), a.getTestScore(), a.getGuardianName(), a.getGuardianPhone(),
                    a.isOnline(), docs, a.getStudent() == null ? null : a.getStudent().getId());
        }
    }

    public record DecisionRequest(@NotNull AdmissionStatus status, LocalDate testOn, BigDecimal testScore, String notes,
                                  Set<UUID> documentsReceived) {
    }

    public record EnrolRequest(@NotNull UUID classId) {
    }

    @GetMapping
    @PreAuthorize("hasAuthority('admissions.manage')")
    public List<ApplicationDto> list() {
        return admissions.findAllByOrderByCreatedAtDesc().stream().map(ApplicationDto::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('admissions.manage')")
    public ApplicationDto create(@Valid @RequestBody ApplicationRequest request) {
        return ApplicationDto.from(submit(request, false));
    }

    /** Shared with the public pre-registration page. */
    public AdmissionApplication submit(ApplicationRequest r, boolean online) {
        if (blank(r.guardianPhone()) && blank(r.applicantPhone())) {
            throw new BadRequestException("Un numéro de téléphone (parent ou candidat) est nécessaire.");
        }
        AdmissionApplication a = new AdmissionApplication();
        a.setAcademicYear(get(years, r.yearId(), "Année"));
        a.setLevel(get(levels, r.levelId(), "Niveau"));
        a.setProgrammeId(r.programmeId());
        a.setReference(numbers.format("admission", "ADM", 5));
        a.setFirstName(r.firstName().trim());
        a.setLastName(r.lastName().trim().toUpperCase());
        a.setGender(r.gender());
        a.setBirthDate(r.birthDate());
        a.setPreviousSchool(r.previousSchool());
        a.setGuardianName(r.guardianName());
        String prefix = school.establishment().getCountry().getPhonePrefix();
        a.setGuardianPhone(com.nanya.etablissement.core.common.Phone.normalize(r.guardianPhone(), prefix));
        a.setApplicantPhone(com.nanya.etablissement.core.common.Phone.normalize(r.applicantPhone(), prefix));
        a.setGuardianEmail(r.guardianEmail());
        a.setApplicantEmail(r.applicantEmail());
        a.setNotes(r.notes());
        a.setOnline(online);
        a = admissions.save(a);
        notify(a, "Nanya : candidature " + a.getReference() + " reçue pour " + a.getFirstName() + ". Nous vous recontacterons.");
        return a;
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('admissions.manage')")
    public ApplicationDto decide(@PathVariable UUID id, @Valid @RequestBody DecisionRequest request) {
        AdmissionApplication a = get(admissions, id, "Candidature");
        if (a.getStatus() == AdmissionStatus.ENROLLED) {
            throw new BadRequestException("Candidat déjà inscrit.");
        }
        AdmissionStatus before = a.getStatus();
        a.setStatus(request.status());
        a.setTestOn(request.testOn());
        a.setTestScore(request.testScore());
        if (request.notes() != null) {
            a.setNotes(request.notes());
        }
        if (request.documentsReceived() != null) {
            a.getDocumentsReceived().clear();
            request.documentsReceived().forEach(d -> a.getDocumentsReceived().add(get(documents, d, "Pièce")));
        }
        if (before != a.getStatus()) {
            switch (a.getStatus()) {
                case TEST_SCHEDULED -> notify(a, "Nanya : test d'admission de " + a.getFirstName() + " le " + a.getTestOn() + ".");
                case ACCEPTED -> notify(a, "Nanya : " + a.getFirstName() + " est admis(e). Présentez-vous pour l'inscription.");
                case REJECTED -> notify(a, "Nanya : nous ne pouvons pas retenir la candidature " + a.getReference() + ".");
                default -> {
                }
            }
        }
        return ApplicationDto.from(a);
    }

    @Operation(summary = "Inscrire un candidat admis : crée l'élève, l'inscription et le parent")
    @PostMapping("/{id}/enrol")
    @PreAuthorize("hasAuthority('admissions.manage') and hasAuthority('students.manage')")
    public ApplicationDto enrol(@PathVariable UUID id, @Valid @RequestBody EnrolRequest request) {
        AdmissionApplication a = get(admissions, id, "Candidature");
        if (a.getStatus() != AdmissionStatus.ACCEPTED) {
            throw new BadRequestException("Seul un candidat admis peut être inscrit.");
        }
        Student s = new Student();
        s.setFirstName(a.getFirstName());
        s.setLastName(a.getLastName());
        s.setGender(a.getGender());
        s.setBirthDate(a.getBirthDate());
        s = school.createStudent(s);
        school.enrol(s, get(classes, request.classId(), "Classe"), EnrolmentType.NEW);
        if (!blank(a.getGuardianPhone())) {
            String[] names = (a.getGuardianName() == null ? "Parent " + a.getLastName() : a.getGuardianName()).trim().split("\\s+", 2);
            school.attachGuardian(s, names[0], names.length > 1 ? names[1] : a.getLastName(), a.getGuardianPhone(), a.getGuardianEmail(),
                    GuardianRelationship.OTHER, true);
        }
        a.setStudent(s);
        a.setStatus(AdmissionStatus.ENROLLED);
        return ApplicationDto.from(a);
    }

    private void notify(AdmissionApplication a, String text) {
        String phone = !blank(a.getGuardianPhone()) ? a.getGuardianPhone() : a.getApplicantPhone();
        notifier.sms(TenantContext.id(), phone, text, "admission");
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
