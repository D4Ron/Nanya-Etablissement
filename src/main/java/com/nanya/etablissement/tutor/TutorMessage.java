package com.nanya.etablissement.tutor;

import com.nanya.etablissement.core.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tutor_messages")
public class TutorMessage extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private TutorConversation conversation;
    /** USER or ASSISTANT. */
    @Column(nullable = false, length = 10)
    private String role;
    @Column(nullable = false, length = 20000)
    private String content;
}
