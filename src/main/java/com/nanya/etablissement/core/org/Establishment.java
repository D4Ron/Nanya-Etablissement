package com.nanya.etablissement.core.org;

import com.nanya.etablissement.core.common.BaseEntity;
import com.nanya.etablissement.core.geo.Country;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/** One school or university. Every establishment-owned row carries its id. */
@Getter
@Setter
@Entity
@Table(name = "establishments")
public class Establishment extends BaseEntity {

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private SchoolGroup group;

    @ManyToOne(optional = false)
    private Country country;

    @Column(nullable = false)
    private String name;

    private String shortName;

    /** Used in addresses and in the X-Establishment header. */
    @Column(nullable = false, unique = true, length = 80)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstablishmentKind kind = EstablishmentKind.SCHOOL;

    private String city;
    private String address;
    private String phone;
    private String email;

    /** Start of the pupils' matricules (NY-26-00042). */
    @Column(length = 6)
    private String matriculePrefix;

    private boolean active = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "establishment_modules", joinColumns = @JoinColumn(name = "establishment_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "module", length = 30, nullable = false)
    private Set<ModuleKey> modules = new HashSet<>();

    public boolean has(ModuleKey module) {
        return modules.contains(module);
    }

    /** Switches modules on, with the modules they depend on. */
    public void setModulesWithDependencies(Set<ModuleKey> wanted) {
        Set<ModuleKey> all = wanted.isEmpty() ? EnumSet.noneOf(ModuleKey.class) : EnumSet.copyOf(wanted);
        boolean grew = true;
        while (grew) {
            grew = false;
            for (ModuleKey module : Set.copyOf(all)) {
                grew |= all.addAll(module.requires());
            }
        }
        modules.clear();
        modules.addAll(all);
    }
}
