package com.nanya.etablissement.school;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.nanya.etablissement.core.identity.Account;
import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "students")
public class Student extends TenantOwned {

    /** The pupil's own account (student space), when they have one. */
    @ManyToOne(fetch = FetchType.LAZY)
    private Account account;
    @Column(nullable = false, length = 32)
    private String matricule;
    @Column(nullable = false)
    private String firstName;
    @Column(nullable = false)
    private String lastName;
    @Column(length = 1)
    private String gender;
    private LocalDate birthDate;
    private String birthPlace;
    @Column(length = 2)
    private String nationality;
    @Enumerated(EnumType.STRING)
    private StudentStatus status = StudentStatus.ACTIVE;
    @Column(length = 2000)
    private String medicalNotes;
    /** Personal data erased on request; results stay (they are kept for good). */
    private Instant anonymizedAt;

    public String fullName() {
        return lastName + " " + firstName;
    }
}
