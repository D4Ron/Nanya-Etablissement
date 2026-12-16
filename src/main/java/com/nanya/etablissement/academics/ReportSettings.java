package com.nanya.etablissement.academics;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "report_settings")
public class ReportSettings extends TenantOwned {

    /** COEFFICIENTS (weighted by subject) or SIMPLE (plain mean). */
    private String style = "COEFFICIENTS";
    private boolean showRank = true;
    /** Printed at the top of report cards: "République Togolaise — Ministère des Enseignements...". */
    private String ministryLine;
    private String motto;
    /** Mark at which a pupil passes, on 20. */
    private java.math.BigDecimal passMark = java.math.BigDecimal.TEN;
}
