package com.nanya.etablissement.nece;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A word or phrase with its translation and reference pronunciation. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "vocabulary_items")
public class VocabularyItem extends BaseEntity {
    @Column(nullable = false, length = 10)
    private String languageCode;
    private UUID lessonId;
    @Column(nullable = false)
    private String term;
    @Column(nullable = false)
    private String translation;
    private String example;
    private String audioUrl;
    private String theme;
}
