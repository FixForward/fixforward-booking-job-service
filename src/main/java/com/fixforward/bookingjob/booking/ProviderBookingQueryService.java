package com.fixforward.bookingjob.booking;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.fixforward.bookingjob.repairjob.RepairJob;
import com.fixforward.bookingjob.repairjob.RepairJobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads bookings and repair jobs belonging to one provider. */
@Service
public class ProviderBookingQueryService {
    private final BookingRepository bookingRepository;
    private final RepairJobRepository repairJobRepository;

    public ProviderBookingQueryService(
            BookingRepository bookingRepository,
            RepairJobRepository repairJobRepository) {
        this.bookingRepository = bookingRepository;
        this.repairJobRepository = repairJobRepository;
    }

    /** Returns only bookings owned by the authenticated customer identity. */
    @Transactional(readOnly = true)
    public List<CustomerBookingResponse> getCustomerBookings(UUID customerId) {
        if (customerId == null) throw new IllegalArgumentException("customerId is required");
        List<Booking> bookings = bookingRepository.findAllByCustomerIdOrderByCreatedAtDesc(customerId);
        if (bookings.isEmpty()) return List.of();
        List<UUID> bookingIds = bookings.stream().map(Booking::getId).toList();
        Map<UUID, RepairJob> jobsByBookingId = repairJobRepository.findAllByBooking_IdIn(bookingIds).stream()
                .collect(Collectors.toMap(job -> job.getBooking().getId(), Function.identity()));
        return bookings.stream()
                .map(booking -> CustomerBookingResponse.from(
                        booking, jobsByBookingId.get(booking.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProviderBookingResponse> getProviderBookings(UUID providerId) {
        if (providerId == null) throw new IllegalArgumentException("providerId is required");
        List<Booking> bookings = bookingRepository.findAllByProviderIdOrderByCreatedAtDesc(providerId);
        if (bookings.isEmpty()) return List.of();
        List<UUID> bookingIds = bookings.stream().map(Booking::getId).toList();
        Map<UUID, RepairJob> jobsByBookingId = repairJobRepository.findAllByBooking_IdIn(bookingIds).stream()
                .collect(Collectors.toMap(job -> job.getBooking().getId(), Function.identity()));
        return bookings.stream()
                .map(booking -> ProviderBookingResponse.from(
                        booking, jobsByBookingId.get(booking.getId())))
                .toList();
    }
}
