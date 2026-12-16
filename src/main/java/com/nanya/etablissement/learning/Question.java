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

/** A question of a quiz or of the question bank. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "questions")
public class Question extends BaseEntity {

    /** Null for a question of the bank (drawn by topic). */
    @ManyToOne(fetch = FetchType.LAZY)
    private Quiz quiz;
    @Enumerated(EnumType.STRING)
    private Product product;
    /** Bank topic: "maths.algebre", "concours.culture-generale"... Used for revision plans. */
    private String topic;
    @Column(nullable = false, length = 4000)
    private String text;
    @Enumerated(EnumType.STRING)
    private QuestionType type = QuestionType.SINGLE_CHOICE;
    private double points = 1.0;
    private int position;
    /** SHORT_ANSWER: accepted answers separated by "|". */
    private String expectedAnswer;
    @Column(length = 4000)
    private String explanation;
    private String audioUrl;
    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Choice> choices = new ArrayList<>();
}
