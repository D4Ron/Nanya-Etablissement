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

/** A learner's pronunciation recording; scored automatically when a scorer is configured, or by a tutor. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "recordings")
public class Recording extends BaseEntity {
    @Column(nullable = false)
    private UUID accountId;
    @Column(length = 10)
    private String languageCode;
    private UUID vocabularyItemId;
    private UUID lessonId;
    @Column(nullable = false)
    private String storagePath;
    private String contentType;
    private long sizeBytes;
    private Double score;
    @Column(length = 2000)
    private String feedback;
    private UUID reviewedBy;
}
