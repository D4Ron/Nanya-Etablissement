package com.nanya.etablissement.learning;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;


/** Where a learner is in a lesson. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "lesson_progress")
public class LessonProgress extends BaseEntity {

    @Column(nullable = false)
    private UUID accountId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Lesson lesson;
    private boolean completed;
    private Instant completedAt;
    private long timeSpentSeconds;
}
