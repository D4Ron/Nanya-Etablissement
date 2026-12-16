package com.nanya.etablissement.learning;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;


/** A file or link attached to a course. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "learning_resources")
public class LearningResource extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Course course;
    @Column(nullable = false)
    private String title;
    private String description;
    @Enumerated(EnumType.STRING)
    private ResourceType type = ResourceType.LINK;
    @Column(nullable = false)
    private String url;
}
