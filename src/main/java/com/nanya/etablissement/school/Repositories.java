package com.nanya.etablissement.school;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Repositories of the school module. Every query is limited to the current establishment by Hibernate. */
public final class Repositories {
    private Repositories() {
    }

    public interface Years extends JpaRepository<AcademicYear, UUID> {
        List<AcademicYear> findAllByOrderByStartsOnDesc();

        Optional<AcademicYear> findFirstByCurrentTrue();
    }

    public interface Periods extends JpaRepository<AcademicPeriod, UUID> {
        List<AcademicPeriod> findByAcademicYearIdOrderByPosition(UUID yearId);
    }

    public interface Cycles extends JpaRepository<Cycle, UUID> {
        List<Cycle> findAllByOrderByPosition();
    }

    public interface Levels extends JpaRepository<Level, UUID> {
        @EntityGraph(attributePaths = "cycle")
        List<Level> findAllByOrderByCyclePositionAscPositionAsc();
    }

    public interface Rooms extends JpaRepository<Room, UUID> {
        @EntityGraph(attributePaths = "campus")
        List<Room> findAllByOrderByName();
    }

    public interface Classes extends JpaRepository<SchoolClass, UUID> {
        @EntityGraph(attributePaths = {"level", "campus", "room", "academicYear"})
        List<SchoolClass> findByAcademicYearIdOrderByName(UUID yearId);
    }

    public interface Students extends JpaRepository<Student, UUID> {
        Optional<Student> findByMatricule(String matricule);

        Optional<Student> findByAccountId(UUID accountId);

        @Query("select s from Student s where lower(concat(s.lastName, ' ', s.firstName, ' ', s.matricule)) like lower(concat('%', ?1, '%')) order by s.lastName, s.firstName")
        List<Student> search(String text);
    }

    public interface Guardians extends JpaRepository<Guardian, UUID> {
        List<Guardian> findByPhone(String phone);

        List<Guardian> findByAccountId(UUID accountId);
    }

    public interface StudentGuardians extends JpaRepository<StudentGuardian, UUID> {
        @EntityGraph(attributePaths = "guardian")
        List<StudentGuardian> findByStudentId(UUID studentId);

        @EntityGraph(attributePaths = "student")
        List<StudentGuardian> findByGuardianAccountId(UUID accountId);

        Optional<StudentGuardian> findByStudentIdAndGuardianId(UUID studentId, UUID guardianId);
    }

    public interface Pickups extends JpaRepository<AuthorizedPickup, UUID> {
        List<AuthorizedPickup> findByStudentId(UUID studentId);
    }

    public interface Enrolments extends JpaRepository<Enrolment, UUID> {
        @EntityGraph(attributePaths = {"student"})
        List<Enrolment> findBySchoolClassIdAndStatusOrderByStudentLastNameAscStudentFirstNameAsc(UUID classId, EnrolmentStatus status);

        @EntityGraph(attributePaths = {"schoolClass", "schoolClass.level", "academicYear"})
        List<Enrolment> findByStudentIdOrderByEnrolledOnDesc(UUID studentId);

        Optional<Enrolment> findByStudentIdAndAcademicYearId(UUID studentId, UUID yearId);

        long countBySchoolClassIdAndStatus(UUID classId, EnrolmentStatus status);
    }

    public interface Staff extends JpaRepository<StaffProfile, UUID> {
        @EntityGraph(attributePaths = "account")
        List<StaffProfile> findAllByOrderByAccountName();

        Optional<StaffProfile> findByAccountId(UUID accountId);
    }

    public interface RequiredDocuments extends JpaRepository<RequiredDocument, UUID> {
    }

    public interface Admissions extends JpaRepository<AdmissionApplication, UUID> {
        @EntityGraph(attributePaths = {"level", "academicYear"})
        List<AdmissionApplication> findAllByOrderByCreatedAtDesc();

        Optional<AdmissionApplication> findByReference(String reference);
    }
}
