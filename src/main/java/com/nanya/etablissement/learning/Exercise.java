package com.nanya.etablissement.learning;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;


/** A practice exercise; the solution is shown on request. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "exercises")
public class Exercise extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Lesson lesson;
    @Column(nullable = false)
    private String title;
    @Column(length = 10000)
    private String statement;
    @Column(length = 4000)
    private String hint;
    @Column(length = 10000)
    private String solution;
    @Enumerated(EnumType.STRING)
    private Difficulty difficulty = Difficulty.MEDIUM;
}
