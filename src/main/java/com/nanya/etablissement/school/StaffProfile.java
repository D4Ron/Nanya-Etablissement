package com.nanya.etablissement.school;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.nanya.etablissement.core.identity.Account;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "staff_profiles")
public class StaffProfile extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Account account;
    private String employeeNumber;
    @Enumerated(EnumType.STRING)
    private StaffPosition position = StaffPosition.TEACHER;
    /** Permanent or part-time (vacataire, paid by the hour). */
    @Enumerated(EnumType.STRING)
    private ContractType contractType = ContractType.PERMANENT;
    private String qualification;
    private LocalDate hiredOn;
    private Integer maxWeeklyHours;
    /** Free text: "lundi matin, jeudi". */
    private String availability;
    private boolean active = true;
}
