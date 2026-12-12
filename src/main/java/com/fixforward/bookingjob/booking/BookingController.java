package com.fixforward.bookingjob.booking;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;\nimport java.util.List;\nimport org.springframework.web.bind.annotation.GetMapping;\nimport org.springframework.web.bind.annotation.RequestHeader;\nimport org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

    private final BookingService bookingService;\n    private final ProviderBookingQueryService providerBookingQueryService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    /**
     * Booking creation is driven exclusively by the validated QuotationAccepted.v1 event.
     * Caller-supplied identifiers are not a trusted booking source.
     */
    @PostMapping
    public ResponseEntity<Void> createBooking() {
        return ResponseEntity.status(HttpStatus.GONE).build();
    }

    @PutMapping("/{bookingId}/appointment")
    public ResponseEntity<AppointmentSchedulingResponse> scheduleAppointment(
            @PathVariable UUID bookingId,
            @Valid @RequestBody AppointmentSchedulingRequest request
    ) {
        Booking booking = bookingService.scheduleAppointment(bookingId, request);
        return ResponseEntity.ok(AppointmentSchedulingResponse.from(booking));
    }

    @PutMapping("/{bookingId}/technician")
    public ResponseEntity<TechnicianAssignmentResponse> assignTechnician(
            @PathVariable UUID bookingId,
            @Valid @RequestBody TechnicianAssignmentRequest request
    ) {
        Booking booking = bookingService.assignTechnician(bookingId, request);
        return ResponseEntity.ok(TechnicianAssignmentResponse.from(booking));
    }
}
