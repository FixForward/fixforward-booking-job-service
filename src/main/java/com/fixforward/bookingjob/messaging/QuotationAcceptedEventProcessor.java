package com.fixforward.bookingjob.messaging;

import com.fixforward.bookingjob.booking.BookingRepository;
import com.fixforward.bookingjob.booking.BookingService;
import com.fixforward.bookingjob.quotation.QuotationAcceptedEvent;
import com.fixforward.bookingjob.quotation.QuotationAcceptedSnapshot;
import com.fixforward.bookingjob.quotation.QuotationSnapshotClient;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;

import java.util.Objects;

@Service
public class QuotationAcceptedEventProcessor {
    private final ProcessedQuotationEventRepository inboxRepository;
    private final BookingRepository bookingRepository;
    private final QuotationSnapshotClient quotationSnapshotClient;
    private final BookingService bookingService;

    public QuotationAcceptedEventProcessor(ProcessedQuotationEventRepository inboxRepository,
            BookingRepository bookingRepository, QuotationSnapshotClient quotationSnapshotClient,
            BookingService bookingService) {
        this.inboxRepository = inboxRepository;
        this.bookingRepository = bookingRepository;
        this.quotationSnapshotClient = quotationSnapshotClient;
        this.bookingService = bookingService;
    }

    @Transactional
    public void process(QuotationAcceptedEvent event) {
        if (event == null || event.eventId() == null || event.occurredAt() == null
                || event.quotationId() == null || event.repairRequestId() == null
                || !"QuotationAccepted".equals(event.eventType()) || event.schemaVersion() != 1) {
            throw new AmqpRejectAndDontRequeueException("Invalid QuotationAccepted.v1 event");
        }
        var previouslyProcessed = inboxRepository.findById(event.eventId());
        if (previouslyProcessed.isPresent()) {
            if (!previouslyProcessed.get().getQuotationId().equals(event.quotationId())) {
                throw new AmqpRejectAndDontRequeueException(
                        "An event ID was reused for a different quotation");
            }
            return;
        }

        final QuotationAcceptedSnapshot snapshot;
        try {
            snapshot = quotationSnapshotClient.getAcceptedSnapshot(event.quotationId());
        } catch (HttpClientErrorException exception) {
            throw new AmqpRejectAndDontRequeueException(
                    "Quotation snapshot rejected the event: " + exception.getStatusCode(), exception);
        }

        if (snapshot == null || !"ACCEPTED".equals(snapshot.status())
                || !Objects.equals(event.quotationId(), snapshot.quotationId())
                || !Objects.equals(event.repairRequestId(), snapshot.repairRequestId())
                || snapshot.customerId() == null || snapshot.providerId() == null) {
            throw new AmqpRejectAndDontRequeueException(
                    "QuotationAccepted event does not match an authoritative accepted quotation");
        }

        // Existing booking lookup occurs only after the event has been checked against the canonical snapshot.
        bookingService.createBookingFromAcceptedQuotation(snapshot);
        inboxRepository.save(new ProcessedQuotationEvent(event.eventId(), event.quotationId()));
    }
}
