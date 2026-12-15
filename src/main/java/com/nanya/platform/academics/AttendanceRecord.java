package com.nanya.platform.academics;

import com.nanya.platform.core.audit.Audited;
import com.nanya.platform.core.common.TenantOwned;
import com.nanya.platform.school.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "attendance_records")
public class AttendanceRecord extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Student student;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private SchoolClass schoolClass;
    @ManyToOne(fetch = FetchType.LAZY)
    private TimetableSlot slot;
    @Column(name = "on_day", nullable = false)
    private LocalDate date;
    @Enumerated(EnumType.STRING)
    private AttendanceStatus status;
    private Integer minutesLate;
    private String reason;
    private boolean justified;
    private UUID recordedBy;
}
