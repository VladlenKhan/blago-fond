package ru.mirea.fund.web.dto;

import ru.mirea.fund.web.domain.AuditEvent;

import java.time.Instant;
import java.util.UUID;

public record AuditView(UUID id, UUID userId, String actor, String eventType, String entityType,
                        UUID entityId, Instant occurredAt, String details, UUID correlationId) {
    public static AuditView from(AuditEvent event) {
        return new AuditView(event.getId(), event.getUserId(), event.getActor(), event.getEventType(),
                event.getEntityType(), event.getEntityId(), event.getOccurredAt(), event.getDetails(),
                event.getCorrelationId());
    }
}
