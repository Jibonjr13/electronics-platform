
package com.electronics.backend.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "refund_investigation_events",
    indexes = {
        @Index(
            name = "idx_refund_investigation_events_case",
            columnList = "investigation_id, created_at"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class RefundInvestigationEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "investigation_id",
        nullable = false
    )
    private RefundInvestigation investigation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "actor_user_id",
        nullable = false
    )
    private User actor;

    @Column(
        name = "event_type",
        nullable = false,
        length = 40
    )
    private String eventType;

    @Column(length = 1000)
    private String note;

    @CreationTimestamp
    @Column(
        name = "created_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime createdAt;
}
