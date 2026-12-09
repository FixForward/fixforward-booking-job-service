package com.fixforward.bookingjob.quotation;

import java.time.Instant;
import java.util.UUID;

public record QuotationAcceptedEvent(
        UUID eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        UUID quotationId,
        UUID repairRequestId) { }
