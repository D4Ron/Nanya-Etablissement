package com.nanya.etablissement.nece;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class NeceRepos {
    private NeceRepos() {
    }

    public interface Links extends JpaRepository<FamilyLink, UUID> {
        List<FamilyLink> findByParentAccountId(UUID parent);

        List<FamilyLink> findByLearnerAccountIdAndConfirmedAtIsNull(UUID learner);

        boolean existsByParentAccountIdAndLearnerAccountIdAndConfirmedAtIsNotNull(UUID parent, UUID learner);

        Optional<FamilyLink> findByParentAccountIdAndLearnerAccountId(UUID parent, UUID learner);
    }

    public interface Languages extends JpaRepository<Language, UUID> {
        List<Language> findAllByOrderByLocalDescNameAsc();
    }

    public interface Vocabulary extends JpaRepository<VocabularyItem, UUID> {
        List<VocabularyItem> findByLanguageCodeOrderByThemeAscTermAsc(String code);
    }

    public interface Recordings extends JpaRepository<Recording, UUID> {
        List<Recording> findByAccountIdOrderByCreatedAtDesc(UUID accountId);

        List<Recording> findByScoreIsNullAndFeedbackIsNullOrderByCreatedAt();
    }

    public interface Opportunities extends JpaRepository<Opportunity, UUID> {
        List<Opportunity> findByPublishedTrueOrderByDeadlineAsc();
    }

    public interface Candidates extends JpaRepository<CandidateProfile, UUID> {
        Optional<CandidateProfile> findByAccountId(UUID accountId);

        List<CandidateProfile> findByVisibleToRecruitersTrue();
    }

    public interface Plans extends JpaRepository<RevisionPlan, UUID> {
        List<RevisionPlan> findByAccountIdOrderByCreatedAtDesc(UUID accountId);
    }

    public interface Partners extends JpaRepository<PartnerUniversity, UUID> {
        List<PartnerUniversity> findByActiveTrueOrderByName();
    }

    public interface Programmes extends JpaRepository<OnlineProgramme, UUID> {
        @EntityGraph(attributePaths = "partner")
        List<OnlineProgramme> findByPublishedTrueOrderByTitle();
    }

    public interface ProgrammeEnrolments extends JpaRepository<ProgrammeEnrolment, UUID> {
        Optional<ProgrammeEnrolment> findByAccountIdAndProgrammeId(UUID accountId, UUID programmeId);

        @EntityGraph(attributePaths = "programme")
        List<ProgrammeEnrolment> findByAccountId(UUID accountId);
    }

    public interface Missions extends JpaRepository<FreelanceMission, UUID> {
        List<FreelanceMission> findByStatusOrderByCreatedAtDesc(MissionStatus status);
    }

    public interface Applications extends JpaRepository<MissionApplication, UUID> {
        List<MissionApplication> findByMissionIdOrderByCreatedAt(UUID missionId);

        boolean existsByMissionIdAndAccountId(UUID missionId, UUID accountId);
    }
}
