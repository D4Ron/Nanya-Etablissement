package com.nanya.etablissement.core.numbering;

import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "document_sequences")
public class DocumentSequence extends TenantOwned {
    @Column(nullable = false, length = 32)
    private String type;
    @Column(name = "seq_year")
    private int year;
    private long lastNumber;

    DocumentSequence(String type, int year) {
        this.type = type;
        this.year = year;
    }
}
