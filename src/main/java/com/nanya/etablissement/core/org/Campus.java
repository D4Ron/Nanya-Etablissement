package com.nanya.etablissement.core.org;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A site of an establishment (a university with two campuses, each with its sections). */
@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "campuses")
public class Campus extends TenantOwned {

    @Column(nullable = false)
    private String name;

    private String city;
    private String address;

    public Campus(String name, String city) {
        this.name = name;
        this.city = city;
    }
}
