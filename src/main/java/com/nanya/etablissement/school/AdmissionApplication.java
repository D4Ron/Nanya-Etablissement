package com.nanya.etablissement.school;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "admission_applications")
public class AdmissionApplication extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AcademicYear academicYear;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Level level;
    private UUID programmeId;
    @Column(nullable = false, length = 32)
    private String reference;
    @Column(nullable = false)
    private String firstName;
    @Column(nullable = false)
    private String lastName;
    @Column(length = 1)
    private String gender;
    private LocalDate birthDate;
    private String previousSchool;
    private String guardianName;
    private String guardianPhone;
    private String guardianEmail;
    /** Applicants of age apply for themselves (university). */
    private String applicantPhone;
    private String applicantEmail;
    @Enumerated(EnumType.STRING)
    private AdmissionStatus status = AdmissionStatus.SUBMITTED;
    private LocalDate testOn;
    private BigDecimal testScore;
    @Column(length = 2000)
    private String notes;
    @ManyToOne(fetch = FetchType.LAZY)
    private Student student;
    /** Submitted from the public pre-registration page. */
    private boolean online;
    @ManyToMany
    @JoinTable(name = "admission_documents", joinColumns = @JoinColumn(name = "application_id"),
            inverseJoinColumns = @JoinColumn(name = "document_id"))
    private Set<RequiredDocument> documentsReceived = new HashSet<>();
}
