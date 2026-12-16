package com.nanya.etablissement.school;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.nanya.etablissement.core.org.Campus;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "rooms")
public class Room extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Campus campus;
    @Column(nullable = false)
    private String name;
    @Enumerated(EnumType.STRING)
    private RoomType type = RoomType.CLASSROOM;
    private Integer capacity;
    private boolean bookable = true;
}
