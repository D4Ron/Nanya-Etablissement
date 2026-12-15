package com.nanya.platform.academics;

import com.nanya.platform.core.audit.Audited;
import com.nanya.platform.core.common.TenantOwned;
import com.nanya.platform.school.*;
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
