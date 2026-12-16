package com.nanya.etablissement.learning;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

/** A course: lessons, exercises, resources and quizzes, for one product. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "courses")
public class Course extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY)
    private LearningSubject subject;
    @ManyToOne(fetch = FetchType.LAZY)
    private LearningLevel level;
    @Column(nullable = false)
    private String title;
    @Column(length = 2000)
    private String description;
    private String coverImageUrl;
    /** For Nanya Langues: the language taught (ee, kbp, rn...). */
    private String languageCode;
    private UUID authorId;
    /** Null: the public NECE catalogue. Set: a school's own course, for its members only. */
    private UUID establishmentId;
    /** Open to every learner without a subscription. */
    private boolean free;
    private boolean published;
    @OneToMany(mappedBy = "course", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<Lesson> lessons = new ArrayList<>();
    @OneToMany(mappedBy = "course", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LearningResource> resources = new ArrayList<>();
}
