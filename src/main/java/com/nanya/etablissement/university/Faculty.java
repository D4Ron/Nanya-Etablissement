package com.nanya.etablissement.university;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "faculties")
public class Faculty extends TenantOwned {

    @Column(nullable = false)
    private String name;
    private String code;
    /** FACULTY (licence, master, doctorate) or INSTITUTE (professional training). */
    @Enumerated(EnumType.STRING)
    private FacultyKind kind = FacultyKind.FACULTY;
    /** Run with a partner university (joint degrees). */
    private boolean affiliated;
}
