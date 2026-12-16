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

/** A lesson of a course. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "lessons")
public class Lesson extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Course course;
    @Column(nullable = false)
    private String title;
    private String summary;
    @Column(length = 100000)
    private String content;
    private String videoUrl;
    /** Nanya Langues: reference pronunciation. */
    private String audioUrl;
    private Integer durationMinutes;
    private int position;
    @OneToMany(mappedBy = "lesson", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Exercise> exercises = new ArrayList<>();
}
