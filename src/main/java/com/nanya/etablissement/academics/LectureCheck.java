package com.nanya.etablissement.academics;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Audited
@Entity
@Table(name = "lecture_checks")
public class LectureCheck extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private TimetableSlot slot;
    @ManyToOne(fetch = FetchType.LAZY)
    private StaffProfile teacher;
    @Column(name = "on_day", nullable = false)
    private LocalDate date;
    /** PRESENT, LATE, ABSENT. */
    @Enumerated(EnumType.STRING)
    private AttendanceStatus status;
    private LocalTime arrivedAt;
    private UUID recordedBy;
}
