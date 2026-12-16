package com.nanya.etablissement.learning;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;


/** A possible answer. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "choices")
public class Choice extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Question question;
    @Column(nullable = false)
    private String text;
    private boolean correct;
    /** Orientation tests: the profile dimension this answer points to (R, I, A, S, E, C). */
    private String dimension;
}
