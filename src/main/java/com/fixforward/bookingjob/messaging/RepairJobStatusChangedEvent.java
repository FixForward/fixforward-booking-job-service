package com.fixforward.bookingjob.messaging;

import java.time.Instant;
import java.util.UUID;

/**
 * Versioned integration contract for a committed repair-job status transition.
 */
public record RepairJobStatusChangedEvent(
        UUID eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        UUID repairJobId,
        UUID bookingId,
        String previousStatus,
        String newStatus
) {
    public static final String EVENT_TYPE = "RepairJobStatusChanged";
    public static final int SCHEMA_VERSION = 1;
    public static final String ROUTING_KEY = "repair-job.status-changed.v1";

    public static RepairJobStatusChangedEvent create(
            UUID repairJobId,
            UUID bookingId,
            String previousStatus,
            String newStatus
    ) {
        return new RepairJobStatusChangedEvent(
                UUID.randomUUID(),
                EVENT_TYPE,
                SCHEMA_VERSION,
                Instant.now(),
                repairJobId,
                bookingId,
                previousStatus,
                newStatus
        );
    }
}
