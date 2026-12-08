package com.fixforward.bookingjob.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "processed_quotation_events")
public class ProcessedQuotationEvent {
    @Id
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;
    @Column(name = "quotation_id", nullable = false, updatable = false)
    private UUID quotationId;
    @Column(name = "processed_at", nullable = false, updatable = false)
    private Instant processedAt;

    protected ProcessedQuotationEvent() { }

    public ProcessedQuotationEvent(UUID eventId, UUID quotationId) {
        this.eventId = eventId;
        this.quotationId = quotationId;
        this.processedAt = Instant.now();
    }

    public UUID getEventId() { return eventId; }
    public UUID getQuotationId() { return quotationId; }
    public Instant getProcessedAt() { return processedAt; }
}
