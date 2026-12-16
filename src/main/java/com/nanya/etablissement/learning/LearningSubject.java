package com.nanya.etablissement.learning;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;


/** A subject of the NECE catalogue (Mathématiques, Ewe, Culture générale...). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "learning_subjects")
public class LearningSubject extends BaseEntity {

    @Column(nullable = false, unique = true, length = 20)
    private String code;
    @Column(nullable = false)
    private String name;
    private String color;
    private String icon;
}
