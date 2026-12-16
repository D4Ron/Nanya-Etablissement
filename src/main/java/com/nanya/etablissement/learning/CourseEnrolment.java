package com.nanya.etablissement.learning;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;


/** A learner following a course. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "course_enrolments")
public class CourseEnrolment extends BaseEntity {

    @Column(nullable = false)
    private UUID accountId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Course course;
    private Instant lastAccessAt;
    private Instant completedAt;
}
