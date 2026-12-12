package com.fixforward.bookingjob;

import com.fixforward.bookingjob.booking.Booking;
import com.fixforward.bookingjob.booking.BookingRepository;
import com.fixforward.bookingjob.repairjob.RepairJob;
import com.fixforward.bookingjob.repairjob.RepairJobRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProviderBookingQueryIntegrationTests {
    @Autowired MockMvc mockMvc;
    @Autowired BookingRepository bookingRepository;
    @Autowired RepairJobRepository repairJobRepository;

    @Test
    void returnsOnlyBookingsAndJobsForAuthenticatedProvider() throws Exception {
        UUID providerId = UUID.randomUUID();
        UUID otherProviderId = UUID.randomUUID();
        Booking owned = createBooking(providerId);
        RepairJob job = repairJobRepository.saveAndFlush(
                RepairJob.create(owned, "BOOKING_CONFIRMED"));
        createBooking(otherProviderId);

        mockMvc.perform(get("/api/v1/bookings/provider")
                        .header("X-Authenticated-Provider-Id", providerId.toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bookingId").value(owned.getId().toString()))
                .andExpect(jsonPath("$[0].repairJob.repairJobId").value(job.getId().toString()))
                .andExpect(jsonPath("$[0].repairJob.status").value("BOOKING_CONFIRMED"));
    }

    @Test
    void rejectsMissingProviderIdentity() throws Exception {
        mockMvc.perform(get("/api/v1/bookings/provider"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsMalformedProviderIdentity() throws Exception {
        mockMvc.perform(get("/api/v1/bookings/provider")
                        .header("X-Authenticated-Provider-Id", "not-a-uuid"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsEmptyListWhenProviderHasNoBookings() throws Exception {
        mockMvc.perform(get("/api/v1/bookings/provider")
                        .header("X-Authenticated-Provider-Id", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    private Booking createBooking(UUID providerId) {
        Booking booking = Booking.create();
        booking.setCustomerId(UUID.randomUUID());
        booking.setRepairRequestId(UUID.randomUUID());
        booking.setQuotationId(UUID.randomUUID());
        booking.setProviderId(providerId);
        booking.setStatus("BOOKING_CONFIRMED");
        return bookingRepository.saveAndFlush(booking);
    }
}
