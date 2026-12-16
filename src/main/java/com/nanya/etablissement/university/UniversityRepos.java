package com.nanya.etablissement.university;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class UniversityRepos {
    private UniversityRepos() {
    }

    public interface Faculties extends JpaRepository<Faculty, UUID> {
        List<Faculty> findAllByOrderByName();
    }

    public interface Departments extends JpaRepository<Department, UUID> {
        List<Department> findByFacultyIdOrderByName(UUID facultyId);
    }

    public interface Programmes extends JpaRepository<Programme, UUID> {
        @EntityGraph(attributePaths = {"department", "department.faculty"})
        List<Programme> findAllByOrderByName();
    }

    public interface Units extends JpaRepository<TeachingUnit, UUID> {
        List<TeachingUnit> findByLevelIdAndSemesterOrderByCode(UUID levelId, int semester);
    }

    public interface Results extends JpaRepository<SemesterResult, UUID> {
        Optional<SemesterResult> findByEnrolmentIdAndPeriodId(UUID enrolmentId, UUID periodId);

        @EntityGraph(attributePaths = {"period", "period.academicYear", "enrolment", "enrolment.schoolClass", "enrolment.schoolClass.level"})
        List<SemesterResult> findByEnrolmentStudentIdOrderByPeriodStartsOn(UUID studentId);
    }
}
