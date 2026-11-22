package ru.mirea.fund.web.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_events")
public class AuditEvent {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private UUID userId;
    @Column(nullable = false, length = 100)
    private String actor;
    @Column(nullable = false, length = 32)
    private String eventType;
    @Column(nullable = false, length = 32)
    private String entityType;
    private UUID entityId;
    @Column(nullable = false)
    private Instant occurredAt = Instant.now();
    @Column(nullable = false, length = 250)
    private String details;
    @Column(nullable = false)
    private UUID correlationId;

    protected AuditEvent() {}

    public AuditEvent(UUID userId, String actor, String eventType, String entityType,
                      UUID entityId, String details, UUID correlationId) {
        this.userId = userId;
        this.actor = actor;
        this.eventType = eventType;
        this.entityType = entityType;
        this.entityId = entityId;
        this.details = details;
        this.correlationId = correlationId;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getActor() { return actor; }
    public String getEventType() { return eventType; }
    public String getEntityType() { return entityType; }
    public UUID getEntityId() { return entityId; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getDetails() { return details; }
    public UUID getCorrelationId() { return correlationId; }
}
