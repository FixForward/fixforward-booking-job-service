package com.fixforward.bookingjob.booking;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    public ResponseEntity<BookingResponse> createBooking(
            @Valid @RequestBody BookingCreationRequest request
    ) {
        Booking booking = bookingService.createBooking(request);
        BookingResponse response = BookingResponse.from(booking);

        return ResponseEntity
                .created(URI.create("/api/v1/bookings/" + booking.getId()))
                .body(response);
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
