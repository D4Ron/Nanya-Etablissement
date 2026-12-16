package com.nanya.etablissement.school;

import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.Phone;
import com.nanya.etablissement.core.identity.*;
import com.nanya.etablissement.core.numbering.DocumentNumbers;
import com.nanya.etablissement.core.org.Establishment;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import com.nanya.etablissement.core.tenancy.TenantContext;
import com.nanya.etablissement.school.Repositories.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/** Enrolment rules shared by the office, imports and admissions. */
@Service
@RequiredArgsConstructor
public class SchoolService {

    private final Students students;
    private final Guardians guardians;
    private final StudentGuardians links;
    private final Enrolments enrolments;
    private final DocumentNumbers numbers;
    private final EstablishmentRepository establishments;
    private final AccountRepository accounts;
    private final MembershipRepository memberships;

    public Establishment establishment() {
        return establishments.findById(TenantContext.require().id()).orElseThrow();
    }

    /** NY-2027-0042: establishment prefix, year of first enrolment, sequence. */
    @Transactional
    public String nextMatricule() {
        Establishment e = establishment();
        String prefix = e.getMatriculePrefix() == null ? "NY" : e.getMatriculePrefix();
        return numbers.format("matricule", prefix, 4);
    }

    @Transactional
    public Student createStudent(Student student) {
        if (student.getMatricule() == null || student.getMatricule().isBlank()) {
            student.setMatricule(nextMatricule());
        } else if (students.findByMatricule(student.getMatricule()).isPresent()) {
            throw new BadRequestException("Matricule déjà utilisé : " + student.getMatricule());
        }
        return students.save(student);
    }

    /** One enrolment per pupil and year; a second call moves the pupil to the new class. */
    @Transactional
    public Enrolment enrol(Student student, SchoolClass schoolClass, EnrolmentType type) {
        if (schoolClass.getCapacity() != null
                && enrolments.countBySchoolClassIdAndStatus(schoolClass.getId(), EnrolmentStatus.ACTIVE) >= schoolClass.getCapacity()) {
            throw new BadRequestException("La classe " + schoolClass.getName() + " est complète (" + schoolClass.getCapacity() + " places).");
        }
        Enrolment enrolment = enrolments.findByStudentIdAndAcademicYearId(student.getId(), schoolClass.getAcademicYear().getId())
                .orElseGet(Enrolment::new);
        if (enrolment.getId() == null) {
            enrolment.setStudent(student);
            enrolment.setAcademicYear(schoolClass.getAcademicYear());
            enrolment.setEnrolledOn(LocalDate.now());
            enrolment.setType(type);
        }
        enrolment.setSchoolClass(schoolClass);
        enrolment.setStatus(EnrolmentStatus.ACTIVE);
        student.setStatus(StudentStatus.ACTIVE);
        return enrolments.save(enrolment);
    }

    /**
     * Finds the guardian by phone in this establishment or creates them, links them to the
     * pupil, and connects them to an existing account with the same number (parent space).
     */
    @Transactional
    public StudentGuardian attachGuardian(Student student, String firstName, String lastName, String rawPhone, String email,
                                          GuardianRelationship relationship, boolean primary) {
        String phone = Phone.normalize(rawPhone, establishment().getCountry().getPhonePrefix());
        if (phone == null || !Phone.isPlausible(phone)) {
            throw new BadRequestException("Numéro du parent invalide : " + rawPhone);
        }
        Guardian guardian = guardians.findByPhone(phone).stream().findFirst().orElseGet(() -> {
            Guardian g = new Guardian();
            g.setFirstName(firstName);
            g.setLastName(lastName);
            g.setPhone(phone);
            g.setEmail(email);
            return guardians.save(g);
        });
        linkAccount(guardian);
        StudentGuardian link = links.findByStudentIdAndGuardianId(student.getId(), guardian.getId()).orElseGet(StudentGuardian::new);
        link.setStudent(student);
        link.setGuardian(guardian);
        link.setRelationship(relationship == null ? GuardianRelationship.OTHER : relationship);
        link.setPrimaryContact(primary);
        link.setPayer(primary);
        return links.save(link);
    }

    /** Gives the parent space to whoever owns the guardian's phone number. */
    @Transactional
    public void linkAccount(Guardian guardian) {
        if (guardian.getAccount() != null) {
            return;
        }
        accounts.findByPhone(guardian.getPhone()).ifPresent(account -> {
            guardian.setAccount(account);
            Establishment e = establishment();
            memberships.findByAccountIdAndEstablishmentIdAndRole(account.getId(), e.getId(), Role.PARENT)
                    .orElseGet(() -> memberships.save(new Membership(account, e, Role.PARENT)));
        });
    }

    public List<Enrolment> enrolmentsOf(SchoolClass schoolClass) {
        return enrolments.findBySchoolClassIdAndStatusOrderByStudentLastNameAscStudentFirstNameAsc(schoolClass.getId(), EnrolmentStatus.ACTIVE);
    }

    public List<Student> childrenOf(java.util.UUID accountId) {
        return links.findByGuardianAccountId(accountId).stream().map(StudentGuardian::getStudent).distinct().toList();
    }
}
