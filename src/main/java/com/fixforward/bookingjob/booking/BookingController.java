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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

    private final BookingService bookingService;
    private final ProviderBookingQueryService providerBookingQueryService;
    private final ProviderIdentityClient providerIdentityClient;

    public BookingController(
            BookingService bookingService,
            ProviderBookingQueryService providerBookingQueryService,
            ProviderIdentityClient providerIdentityClient) {
        this.bookingService = bookingService;
        this.providerBookingQueryService = providerBookingQueryService;
        this.providerIdentityClient = providerIdentityClient;
    }

    /** Provider-owned bookings and their associated repair-job summaries. */
    @GetMapping("/provider")
    public List<ProviderBookingResponse> getProviderBookings(
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated provider token is missing");
        }
        try {
            UUID providerId = providerIdentityClient.getProviderId(authorizationHeader);
            return providerBookingQueryService.getProviderBookings(providerId);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated provider token is invalid");
        } catch (RestClientResponseException exception) {
            throw new ResponseStatusException(exception.getStatusCode(),
                    "Provider identity could not be verified by Provider Service");
        }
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
            @Valid @RequestBody AppointmentSchedulingRequest request) {
        Booking booking = bookingService.scheduleAppointment(bookingId, request);
        return ResponseEntity.ok(AppointmentSchedulingResponse.from(booking));
    }

    @PutMapping("/{bookingId}/technician")
    public ResponseEntity<TechnicianAssignmentResponse> assignTechnician(
            @PathVariable UUID bookingId,
            @Valid @RequestBody TechnicianAssignmentRequest request) {
        Booking booking = bookingService.assignTechnician(bookingId, request);
        return ResponseEntity.ok(TechnicianAssignmentResponse.from(booking));
    }
}
