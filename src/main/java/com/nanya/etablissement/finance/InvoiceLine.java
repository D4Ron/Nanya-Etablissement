package com.nanya.etablissement.finance;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;


@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "invoice_lines")
public class InvoiceLine extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Invoice invoice;
    @ManyToOne(fetch = FetchType.LAZY)
    private FeeItem feeItem;
    @Column(nullable = false)
    private String label;
    @Column(nullable = false)
    private BigDecimal amount;
    private LocalDate dueOn;
}
