package com.nanya.etablissement.school;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "enrolments")
public class Enrolment extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Student student;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AcademicYear academicYear;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private SchoolClass schoolClass;
    @Enumerated(EnumType.STRING)
    private EnrolmentType type = EnrolmentType.NEW;
    @Enumerated(EnumType.STRING)
    private EnrolmentStatus status = EnrolmentStatus.ACTIVE;
    private LocalDate enrolledOn;
    private String notes;
}
