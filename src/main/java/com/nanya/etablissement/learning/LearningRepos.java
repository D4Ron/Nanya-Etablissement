package com.nanya.etablissement.learning;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class LearningRepos {
    private LearningRepos() {
    }

    public interface Subjects extends JpaRepository<LearningSubject, UUID> {
        Optional<LearningSubject> findByCode(String code);

        List<LearningSubject> findAllByOrderByName();
    }

    public interface Levels extends JpaRepository<LearningLevel, UUID> {
        List<LearningLevel> findByProductOrderByPosition(Product product);
    }

    public interface Courses extends JpaRepository<Course, UUID> {
        @EntityGraph(attributePaths = {"subject", "level"})
        @Query("select c from Course c where c.product = ?1 and c.published = true and (c.establishmentId is null or c.establishmentId in ?2) order by c.title")
        List<Course> catalogue(Product product, Collection<UUID> establishments);

        @EntityGraph(attributePaths = {"subject", "level"})
        List<Course> findByAuthorIdOrderByTitle(UUID authorId);
    }

    public interface Lessons extends JpaRepository<Lesson, UUID> {
        List<Lesson> findByCourseIdOrderByPosition(UUID courseId);
    }

    public interface Exercises extends JpaRepository<Exercise, UUID> {
    }

    public interface Quizzes extends JpaRepository<Quiz, UUID> {
        List<Quiz> findByCourseIdAndPublishedTrue(UUID courseId);

        List<Quiz> findByProductAndPublishedTrueAndCourseIsNullOrderByTitle(Product product);
    }

    public interface Questions extends JpaRepository<Question, UUID> {
        List<Question> findByQuizIsNullAndTopicStartingWith(String topic);

        @Query("select distinct q.topic from Question q where q.quiz is null and q.product = ?1 and q.topic is not null order by q.topic")
        List<String> topics(Product product);
    }

    public interface Attempts extends JpaRepository<Attempt, UUID> {
        long countByQuizIdAndAccountIdAndSubmittedAtIsNotNull(UUID quizId, UUID accountId);

        long countByQuizIdAndAccountId(UUID quizId, UUID accountId);

        @EntityGraph(attributePaths = "quiz")
        List<Attempt> findByAccountIdAndSubmittedAtIsNotNullOrderByStartedAtDesc(UUID accountId);

        List<Attempt> findByQuizIdAndAwaitingGradingTrueOrderBySubmittedAtAsc(UUID quizId);
    }

    public interface Enrolments extends JpaRepository<CourseEnrolment, UUID> {
        Optional<CourseEnrolment> findByAccountIdAndCourseId(UUID accountId, UUID courseId);

        @EntityGraph(attributePaths = "course")
        List<CourseEnrolment> findByAccountIdOrderByLastAccessAtDesc(UUID accountId);
    }

    public interface Progress extends JpaRepository<LessonProgress, UUID> {
        Optional<LessonProgress> findByAccountIdAndLessonId(UUID accountId, UUID lessonId);

        long countByAccountIdAndLessonCourseIdAndCompletedTrue(UUID accountId, UUID courseId);
    }

    public interface Events extends JpaRepository<ProgressEvent, UUID> {
        List<ProgressEvent> findTop200ByAccountIdOrderByCreatedAtDesc(UUID accountId);
    }
}
