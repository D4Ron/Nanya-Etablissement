package com.nanya.etablissement.finance;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** How an establishment reads payment deadlines: when a pupil turns yellow, red, and whether red blocks access. */
@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "finance_settings")
public class FinanceSettings extends TenantOwned {

    /** An instalment due within this many days turns the pupil yellow. */
    private int warningDays = 7;

    /** Days after the due date before an unpaid instalment turns the pupil red. */
    private int graceDays = 0;

    /** Red pupils are refused at the gate. Off by default. */
    private boolean blockAccess = false;
}
