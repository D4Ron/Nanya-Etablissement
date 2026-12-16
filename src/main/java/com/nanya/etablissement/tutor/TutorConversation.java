package com.nanya.etablissement.tutor;

import com.nanya.etablissement.core.common.BaseEntity;
import com.nanya.etablissement.learning.Product;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A conversation between a learner and the AI tutor, optionally about a lesson or exercise. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tutor_conversations")
public class TutorConversation extends BaseEntity {
    @Column(nullable = false)
    private UUID accountId;
    @Enumerated(EnumType.STRING)
    private Product product;
    private String title;
    private UUID lessonId;
    private UUID exerciseId;
    @OneToMany(mappedBy = "conversation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<TutorMessage> messages = new ArrayList<>();
}
