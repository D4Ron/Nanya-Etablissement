package com.nanya.etablissement.academics;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "grades")
public class Grade extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Assessment assessment;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Student student;
    private BigDecimal score;
    private boolean absent;
    private String comment;

    /** The mark brought back to /20. */
    public BigDecimal onTwenty() {
        if (score == null) {
            return null;
        }
        return score.multiply(BigDecimal.valueOf(20)).divide(assessment.getMaxScore(), 4, RoundingMode.HALF_UP);
    }
}
