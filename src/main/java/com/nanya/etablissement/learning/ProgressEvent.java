package com.nanya.etablissement.learning;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** One line of the learner's single progression history across the four NECE products. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "progress_events")
public class ProgressEvent extends BaseEntity {
    @Column(nullable = false)
    private UUID accountId;
    @Enumerated(EnumType.STRING)
    private Product product;
    /** LESSON_DONE, COURSE_DONE, QUIZ, CERTIFICATE, RECORDING... */
    @Column(length = 30)
    private String kind;
    private UUID refId;
    private String label;
    private Double scorePercent;
}
