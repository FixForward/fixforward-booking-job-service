package com.fixforward.bookingjob.booking;

import com.fixforward.bookingjob.repairjob.RepairJob;
import com.fixforward.bookingjob.repairjob.RepairJobRepository;
import com.fixforward.bookingjob.repairjob.RepairJobStatus;
import com.fixforward.bookingjob.repairjob.RepairJobStatusHistory;
import com.fixforward.bookingjob.repairjob.RepairJobStatusHistoryRepository;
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

    @Transactional
    public Booking createBooking(BookingCreationRequest request) {
        if (bookingRepository.existsByQuotationId(request.quotationId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A booking already exists for this quotation"
            );
        }

        Booking booking = new Booking();
        booking.setCustomerId(request.customerId());
        booking.setRepairRequestId(request.repairRequestId());
        booking.setQuotationId(request.quotationId());
        booking.setProviderId(request.providerId());
        booking.setStatus(BOOKING_CONFIRMED);

        Booking savedBooking = bookingRepository.saveAndFlush(booking);

        RepairJob repairJob = new RepairJob();
        repairJob.setBooking(savedBooking);
        repairJob.setStatus(RepairJobStatus.BOOKING_CONFIRMED.name());
        RepairJob savedRepairJob = repairJobRepository.saveAndFlush(repairJob);
        statusHistoryRepository.saveAndFlush(new RepairJobStatusHistory(
                savedRepairJob,
                null,
                RepairJobStatus.BOOKING_CONFIRMED.name()
        ));

        return savedBooking;
    }

    @Transactional
    public Booking scheduleAppointment(UUID bookingId, AppointmentSchedulingRequest request) {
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

        booking.setAppointmentDate(request.appointmentDate());
        booking.setTimeSlot(request.timeSlot());

        return bookingRepository.saveAndFlush(booking);
    }

    @Transactional
    public Booking assignTechnician(UUID bookingId, TechnicianAssignmentRequest request) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Booking not found"
                ));

        booking.setTechnicianId(request.technicianId());
        return bookingRepository.saveAndFlush(booking);
    }
}
