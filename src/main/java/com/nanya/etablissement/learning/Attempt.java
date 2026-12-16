package com.nanya.etablissement.learning;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;


/** One try at a quiz by a learner. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "attempts")
public class Attempt extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Quiz quiz;
    @Column(nullable = false)
    private UUID accountId;
    private int number;
    private Instant startedAt;
    /** Timed quizzes: answers after this are not counted. */
    private Instant deadline;
    private Instant submittedAt;
    private double score;
    private double maxScore;
    private boolean passed;
    /** Comma-separated ids of the questions drawn for this attempt. */
    @Column(length = 8000)
    private String questionIds;
    /** JSON: per topic {"topic": [right, total]} or per dimension for orientation tests. */
    @Column(length = 4000)
    private String breakdown;

    /** Has free answers (OPEN questions) still to be marked by a teacher. */
    private boolean awaitingGrading;

    /** JSON: free answers {"questionId": {"text": "...", "points": 1.5}}. */
    @Column(length = 20000)
    private String openAnswers;

    @Column(length = 2000)
    private String feedback;

    private Instant gradedAt;

    private UUID gradedBy;
}
