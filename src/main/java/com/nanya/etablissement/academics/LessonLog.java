package com.nanya.etablissement.academics;

import com.nanya.etablissement.core.audit.Audited;
import com.nanya.etablissement.core.common.TenantOwned;
import com.nanya.etablissement.school.*;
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
@Table(name = "lesson_logs")
public class LessonLog extends TenantOwned {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private TeachingAssignment assignment;
    private LocalDate taughtOn;
    @Column(nullable = false)
    private String title;
    @Column(length = 4000)
    private String content;
    @Column(length = 2000)
    private String homework;
    private LocalDate homeworkDueOn;
    private UUID authorId;
}
