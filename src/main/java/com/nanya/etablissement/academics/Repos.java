package com.nanya.etablissement.academics;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class Repos {
    private Repos() {
    }

    public interface Subjects extends JpaRepository<Subject, UUID> {
        List<Subject> findAllByOrderByName();
    }

    public interface Curriculum extends JpaRepository<CurriculumEntry, UUID> {
        @EntityGraph(attributePaths = "subject")
        List<CurriculumEntry> findByLevelId(UUID levelId);

        Optional<CurriculumEntry> findByLevelIdAndSubjectId(UUID levelId, UUID subjectId);
    }

    public interface Assignments extends JpaRepository<TeachingAssignment, UUID> {
        @EntityGraph(attributePaths = {"subject", "teacher", "teacher.account", "schoolClass"})
        List<TeachingAssignment> findBySchoolClassId(UUID classId);

        @EntityGraph(attributePaths = {"subject", "schoolClass", "schoolClass.level"})
        List<TeachingAssignment> findByTeacherId(UUID teacherId);

        Optional<TeachingAssignment> findBySchoolClassIdAndSubjectId(UUID classId, UUID subjectId);
    }

    public interface Slots extends JpaRepository<TimetableSlot, UUID> {
        @EntityGraph(attributePaths = {"assignment", "assignment.subject", "assignment.teacher", "assignment.teacher.account", "assignment.schoolClass", "room"})
        List<TimetableSlot> findByAssignmentSchoolClassIdOrderByWeekdayAscStartsAtAsc(UUID classId);

        @EntityGraph(attributePaths = {"assignment", "assignment.subject", "assignment.schoolClass", "room"})
        List<TimetableSlot> findByAssignmentTeacherIdOrderByWeekdayAscStartsAtAsc(UUID teacherId);

        @EntityGraph(attributePaths = {"assignment", "assignment.teacher", "assignment.schoolClass", "room"})
        List<TimetableSlot> findByWeekday(int weekday);
    }

    public interface Lessons extends JpaRepository<LessonLog, UUID> {
        List<LessonLog> findByAssignmentIdOrderByTaughtOnDesc(UUID assignmentId);

        @EntityGraph(attributePaths = {"assignment", "assignment.subject"})
        List<LessonLog> findByAssignmentSchoolClassIdAndHomeworkDueOnGreaterThanEqualOrderByHomeworkDueOn(UUID classId, LocalDate from);
    }

    public interface Attendance extends JpaRepository<AttendanceRecord, UUID> {
        List<AttendanceRecord> findBySchoolClassIdAndDate(UUID classId, LocalDate date);

        Optional<AttendanceRecord> findByStudentIdAndDateAndSlotId(UUID studentId, LocalDate date, UUID slotId);

        Optional<AttendanceRecord> findByStudentIdAndDateAndSlotIsNull(UUID studentId, LocalDate date);

        List<AttendanceRecord> findByStudentIdAndDateBetweenOrderByDateDesc(UUID studentId, LocalDate from, LocalDate to);

        List<AttendanceRecord> findByDate(LocalDate date);
    }

    public interface LectureChecks extends JpaRepository<LectureCheck, UUID> {
        Optional<LectureCheck> findBySlotIdAndDate(UUID slotId, LocalDate date);

        @EntityGraph(attributePaths = {"slot", "teacher", "teacher.account"})
        List<LectureCheck> findByDateBetween(LocalDate from, LocalDate to);
    }

    public interface Assessments extends JpaRepository<Assessment, UUID> {
        @EntityGraph(attributePaths = {"assignment", "assignment.subject", "period"})
        List<Assessment> findByAssignmentSchoolClassIdOrderByHeldOnDesc(UUID classId);
    }

    public interface Grades extends JpaRepository<Grade, UUID> {
        @EntityGraph(attributePaths = "student")
        List<Grade> findByAssessmentId(UUID assessmentId);

        Optional<Grade> findByAssessmentIdAndStudentId(UUID assessmentId, UUID studentId);

        @EntityGraph(attributePaths = {"assessment", "assessment.assignment"})
        @Query("select g from Grade g where g.assessment.period.id = ?1 and g.assessment.assignment.schoolClass.id = ?2")
        List<Grade> forClassAndPeriod(UUID periodId, UUID classId);

        @EntityGraph(attributePaths = {"assessment", "assessment.assignment", "assessment.assignment.subject", "assessment.period"})
        @Query("select g from Grade g where g.student.id = ?1 and g.assessment.publishedAt is not null order by g.assessment.heldOn desc")
        List<Grade> publishedFor(UUID studentId);
    }

    public interface Decisions extends JpaRepository<YearDecision, UUID> {
        Optional<YearDecision> findByEnrolmentId(UUID enrolmentId);

        List<YearDecision> findByEnrolmentIdIn(Collection<UUID> ids);
    }

    public interface Skills extends JpaRepository<SkillRecord, UUID> {
        List<SkillRecord> findByStudentIdAndPeriodIdOrderByDomainAscSkillAsc(UUID studentId, UUID periodId);
    }

    public interface Settings extends JpaRepository<ReportSettings, UUID> {
        Optional<ReportSettings> findFirstBy();
    }
}
