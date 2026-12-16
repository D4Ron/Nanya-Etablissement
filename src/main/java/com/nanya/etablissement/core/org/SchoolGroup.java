package com.nanya.etablissement.core.org;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A group of establishments run together (Groupe Nanya). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "school_groups")
public class SchoolGroup extends BaseEntity {

    @Column(nullable = false)
    private String name;

    public SchoolGroup(String name) {
        this.name = name;
    }
}
