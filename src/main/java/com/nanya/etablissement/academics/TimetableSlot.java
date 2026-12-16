package com.nanya.etablissement.academics;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "timetable_slots")
public class TimetableSlot extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private TeachingAssignment assignment;
    @ManyToOne(fetch = FetchType.LAZY)
    private Room room;
    /** 1 = Monday ... 6 = Saturday. */
    private int weekday;
    private LocalTime startsAt;
    private LocalTime endsAt;
}
