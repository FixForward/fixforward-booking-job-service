package com.fixforward.bookingjob.booking;

import com.fixforward.bookingjob.repairjob.RepairJob;
import com.fixforward.bookingjob.repairjob.RepairJobRepository;
import com.fixforward.bookingjob.repairjob.RepairJobStatus;
import com.fixforward.bookingjob.repairjob.RepairJobStatusHistory;
import com.fixforward.bookingjob.repairjob.RepairJobStatusHistoryRepository;
import com.fixforward.bookingjob.quotation.QuotationAcceptedSnapshot;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.UUID;

@Service
public class BookingService {

    private static final String BOOKING_CONFIRMED = "BOOKING_CONFIRMED";

    private final BookingRepository bookingRepository;
    private final RepairJobRepository repairJobRepository;
    private final RepairJobStatusHistoryRepository statusHistoryRepository;

    public BookingService(
            BookingRepository bookingRepository,
            RepairJobRepository repairJobRepository,
            RepairJobStatusHistoryRepository statusHistoryRepository
    ) {
        this.bookingRepository = bookingRepository;
        this.repairJobRepository = repairJobRepository;
        this.statusHistoryRepository = statusHistoryRepository;
    }

    /**
     * Creates a booking only from an authoritative, accepted quotation snapshot.
     * Repeated deliveries for the same quotation return the existing booking.
     */
    @Transactional
    public Booking createBookingFromAcceptedQuotation(QuotationAcceptedSnapshot snapshot) {
        if (snapshot == null || !"ACCEPTED".equals(snapshot.status())
                || snapshot.quotationId() == null || snapshot.repairRequestId() == null
                || snapshot.customerId() == null || snapshot.providerId() == null) {
            throw new IllegalArgumentException("A complete accepted quotation snapshot is required");
        }
        var existing = bookingRepository.findByQuotationId(snapshot.quotationId());
        if (existing.isPresent()) {
            Booking booking = existing.get();
            if (!booking.getCustomerId().equals(snapshot.customerId())
                    || !booking.getRepairRequestId().equals(snapshot.repairRequestId())
                    || !booking.getProviderId().equals(snapshot.providerId())) {
                throw new IllegalStateException("Existing booking does not match the accepted quotation");
            }
            return booking;
        }
        Booking booking = Booking.create();
        booking.setCustomerId(snapshot.customerId());
        booking.setRepairRequestId(snapshot.repairRequestId());
        booking.setQuotationId(snapshot.quotationId());
        booking.setProviderId(snapshot.providerId());
        booking.setStatus(BOOKING_CONFIRMED);
        Booking savedBooking = bookingRepository.saveAndFlush(booking);
        RepairJob repairJob = RepairJob.create(savedBooking, RepairJobStatus.BOOKING_CONFIRMED.name());
        RepairJob savedRepairJob = repairJobRepository.saveAndFlush(repairJob);
        statusHistoryRepository.saveAndFlush(new RepairJobStatusHistory(
                savedRepairJob, null, RepairJobStatus.BOOKING_CONFIRMED.name()));
        return savedBooking;
    }

    @Transactional
    public Booking scheduleAppointment(UUID bookingId, UUID providerId, AppointmentSchedulingRequest request) {
        if (request.appointmentDate().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Appointment date cannot be in the past"
            );
        }

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Booking not found"
                ));

        requireProviderOwnership(booking, providerId);
        booking.setAppointmentDate(request.appointmentDate());
        booking.setTimeSlot(request.timeSlot());

        return bookingRepository.saveAndFlush(booking);
    }

    @Transactional
    public Booking assignTechnician(UUID bookingId, UUID providerId, TechnicianAssignmentRequest request) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Booking not found"
                ));

        requireProviderOwnership(booking, providerId);
        booking.setTechnicianId(request.technicianId());
        return bookingRepository.saveAndFlush(booking);
    }

    private void requireProviderOwnership(Booking booking, UUID providerId) {
        if (providerId == null || !providerId.equals(booking.getProviderId())) {
            // Hide the existence of bookings owned by another provider.
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found");
        }
    }
}
