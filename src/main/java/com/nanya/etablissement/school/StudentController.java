package com.nanya.etablissement.school;

import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.RequiresModule;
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

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.nanya.etablissement.core.common.Lookup.get;

@Tag(name = "Élèves et familles")
@RestController
@RequestMapping("/api/school")
@RequiresModule(ModuleKey.SCHOOL)
@RequiredArgsConstructor
@Transactional
public class StudentController {

    private final Students students;
    private final Classes classes;
    private final Enrolments enrolments;
    private final StudentGuardians links;
    private final Pickups pickups;
    private final SchoolService school;

    public record StudentDto(UUID id, String matricule, String firstName, String lastName, String gender, LocalDate birthDate,
                             String birthPlace, String nationality, StudentStatus status) {
        static StudentDto from(Student s) {
            return new StudentDto(s.getId(), s.getMatricule(), s.getFirstName(), s.getLastName(), s.getGender(), s.getBirthDate(),
                    s.getBirthPlace(), s.getNationality(), s.getStatus());
        }
    }

    public record GuardianInput(@NotBlank String firstName, @NotBlank String lastName, @NotBlank String phone, String email,
                                GuardianRelationship relationship) {
    }

    public record StudentRequest(@NotBlank String firstName, @NotBlank String lastName, String gender, LocalDate birthDate,
                                 String birthPlace, String nationality, String matricule, String medicalNotes, UUID classId,
                                 EnrolmentType enrolmentType, @Valid GuardianInput guardian) {
    }

    public record EnrolmentDto(UUID id, UUID yearId, String yearName, UUID classId, String className, String levelName,
                               EnrolmentType type, EnrolmentStatus status, LocalDate enrolledOn) {
        static EnrolmentDto from(Enrolment e) {
            return new EnrolmentDto(e.getId(), e.getAcademicYear().getId(), e.getAcademicYear().getName(), e.getSchoolClass().getId(),
                    e.getSchoolClass().getName(), e.getSchoolClass().getLevel().getName(), e.getType(), e.getStatus(), e.getEnrolledOn());
        }
    }

    public record GuardianDto(UUID linkId, UUID guardianId, String name, String phone, String email, GuardianRelationship relationship,
                              boolean primaryContact, boolean payer, boolean canPickUp, boolean hasAccount) {
        static GuardianDto from(StudentGuardian l) {
            Guardian g = l.getGuardian();
            return new GuardianDto(l.getId(), g.getId(), g.fullName(), g.getPhone(), g.getEmail(), l.getRelationship(),
                    l.isPrimaryContact(), l.isPayer(), l.isCanPickUp(), g.getAccount() != null);
        }
    }

    public record PickupDto(UUID id, String fullName, String relationship, String phone, String idDocumentType, String idDocumentNumber,
                            LocalDate validUntil) {
        static PickupDto from(AuthorizedPickup p) {
            return new PickupDto(p.getId(), p.getFullName(), p.getRelationship(), p.getPhone(), p.getIdDocumentType(), p.getIdDocumentNumber(), p.getValidUntil());
        }
    }

    public record PickupRequest(@NotBlank String fullName, String relationship, String phone, String idDocumentType,
                                String idDocumentNumber, LocalDate validUntil) {
    }

    public record StudentFile(StudentDto student, String medicalNotes, List<EnrolmentDto> history, List<GuardianDto> guardians,
                              List<PickupDto> pickups) {
    }

    public record EnrolRequest(@NotNull UUID classId, EnrolmentType type) {
    }

    @GetMapping("/students")
    @PreAuthorize("hasAuthority('students.view')")
    public List<StudentDto> search(@RequestParam(defaultValue = "") String q) {
        return students.search(q.trim()).stream().limit(200).map(StudentDto::from).toList();
    }

    @GetMapping("/classes/{classId}/students")
    @PreAuthorize("hasAuthority('students.view') or hasAuthority('attendance.record')")
    public List<StudentDto> inClass(@PathVariable UUID classId) {
        get(classes, classId, "Classe");
        return enrolments.findBySchoolClassIdAndStatusOrderByStudentLastNameAscStudentFirstNameAsc(classId, EnrolmentStatus.ACTIVE)
                .stream().map(e -> StudentDto.from(e.getStudent())).toList();
    }

    @Operation(summary = "Créer un élève, l'inscrire dans une classe et rattacher un parent, en une fois")
    @PostMapping("/students")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('students.manage')")
    public StudentFile create(@Valid @RequestBody StudentRequest request) {
        Student s = new Student();
        apply(s, request);
        s.setMatricule(request.matricule());
        s = school.createStudent(s);
        if (request.classId() != null) {
            school.enrol(s, get(classes, request.classId(), "Classe"), request.enrolmentType() == null ? EnrolmentType.NEW : request.enrolmentType());
        }
        if (request.guardian() != null) {
            GuardianInput g = request.guardian();
            school.attachGuardian(s, g.firstName(), g.lastName(), g.phone(), g.email(), g.relationship(), true);
        }
        return file(s.getId());
    }

    @GetMapping("/students/{id}")
    @PreAuthorize("hasAuthority('students.view')")
    public StudentFile file(@PathVariable UUID id) {
        Student s = get(students, id, "Élève");
        return new StudentFile(StudentDto.from(s), s.getMedicalNotes(),
                enrolments.findByStudentIdOrderByEnrolledOnDesc(id).stream().map(EnrolmentDto::from).toList(),
                links.findByStudentId(id).stream().map(GuardianDto::from).toList(),
                pickups.findByStudentId(id).stream().map(PickupDto::from).toList());
    }

    @PutMapping("/students/{id}")
    @PreAuthorize("hasAuthority('students.manage')")
    public StudentFile update(@PathVariable UUID id, @Valid @RequestBody StudentRequest request) {
        apply(get(students, id, "Élève"), request);
        return file(id);
    }

    @Operation(summary = "Inscrire ou réinscrire l'élève pour l'année de la classe")
    @PostMapping("/students/{id}/enrolments")
    @PreAuthorize("hasAuthority('students.manage')")
    public EnrolmentDto enrol(@PathVariable UUID id, @Valid @RequestBody EnrolRequest request) {
        return EnrolmentDto.from(school.enrol(get(students, id, "Élève"), get(classes, request.classId(), "Classe"),
                request.type() == null ? EnrolmentType.RE_ENROLMENT : request.type()));
    }

    @PostMapping("/students/{id}/leave")
    @PreAuthorize("hasAuthority('students.manage')")
    public StudentDto leave(@PathVariable UUID id) {
        Student s = get(students, id, "Élève");
        s.setStatus(StudentStatus.LEFT);
        enrolments.findByStudentIdOrderByEnrolledOnDesc(id).stream().filter(e -> e.getStatus() == EnrolmentStatus.ACTIVE)
                .forEach(e -> e.setStatus(EnrolmentStatus.WITHDRAWN));
        return StudentDto.from(s);
    }

    @PostMapping("/students/{id}/guardians")
    @PreAuthorize("hasAuthority('students.manage')")
    public GuardianDto addGuardian(@PathVariable UUID id, @Valid @RequestBody GuardianInput request) {
        Student s = get(students, id, "Élève");
        boolean first = links.findByStudentId(id).isEmpty();
        return GuardianDto.from(school.attachGuardian(s, request.firstName(), request.lastName(), request.phone(), request.email(),
                request.relationship(), first));
    }

    @PostMapping("/students/{id}/pickups")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('students.manage')")
    public PickupDto addPickup(@PathVariable UUID id, @Valid @RequestBody PickupRequest request) {
        AuthorizedPickup p = new AuthorizedPickup();
        p.setStudent(get(students, id, "Élève"));
        p.setFullName(request.fullName());
        p.setRelationship(request.relationship());
        p.setPhone(request.phone());
        p.setIdDocumentType(request.idDocumentType());
        p.setIdDocumentNumber(request.idDocumentNumber());
        p.setValidUntil(request.validUntil());
        return PickupDto.from(pickups.save(p));
    }

    private void apply(Student s, StudentRequest r) {
        if (r.gender() != null && !r.gender().matches("[FM]")) {
            throw new BadRequestException("Sexe : F ou M");
        }
        s.setFirstName(r.firstName().trim());
        s.setLastName(r.lastName().trim().toUpperCase());
        s.setGender(r.gender());
        s.setBirthDate(r.birthDate());
        s.setBirthPlace(r.birthPlace());
        s.setNationality(r.nationality());
        s.setMedicalNotes(r.medicalNotes());
    }
}
