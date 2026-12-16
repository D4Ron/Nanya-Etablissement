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

/** An auto-corrected quiz, test, level test, mock exam or orientation test. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "quizzes")
public class Quiz extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    private Course course;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Product product;
    @Column(nullable = false)
    private String title;
    @Column(length = 2000)
    private String instructions;
    @Enumerated(EnumType.STRING)
    private QuizType type = QuizType.QUIZ;
    /** Timed: the attempt closes on its own at the deadline. */
    private Integer durationMinutes;
    private Integer maxAttempts;
    private Instant availableFrom;
    private Instant dueAt;
    /** Percentage needed to pass (level tests, certificates). */
    private int passPercent = 50;
    /** Mock exams: questions drawn at random from the bank for this topic... */
    private String drawTopic;
    /** ...this many of them. */
    private Integer drawCount;
    /** A certificate is issued when passed. */
    private boolean certifying;
    private UUID authorId;
    private UUID establishmentId;
    private boolean published;
    @OneToMany(mappedBy = "quiz", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<Question> questions = new ArrayList<>();
}
