package com.nanya.etablissement.finance;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.Student;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/** An exemption: a pupil in arrears is still let in until a date (arrangement with the family, hardship...). */
@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "fee_waivers")
public class FeeWaiver extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Student student;

    @Column(nullable = false)
    private LocalDate untilOn;

    @Column(nullable = false)
    private String reason;

    private UUID grantedBy;
}
