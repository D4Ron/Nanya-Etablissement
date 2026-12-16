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

/** A language taught on Nanya Langues, local languages included. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "languages")
public class Language extends BaseEntity {
    @Column(nullable = false, unique = true, length = 10)
    private String code;
    @Column(nullable = false)
    private String name;
    /** Name in the language itself. */
    private String nativeName;
    /** A national language rather than an international one. */
    private boolean local;
    @Column(length = 2)
    private String countryCode;
}
