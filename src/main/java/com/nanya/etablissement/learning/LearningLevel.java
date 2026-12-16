package com.nanya.etablissement.learning;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;


/** A level of a product: CP1...Terminale (School), A1...C1 (Langues), L1... (University). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "learning_levels")
public class LearningLevel extends BaseEntity {

    @Enumerated(EnumType.STRING)
    private Product product;
    @Column(nullable = false, length = 20)
    private String code;
    @Column(nullable = false)
    private String name;
    private int position;
}
