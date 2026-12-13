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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CustomerBookingQueryIntegrationTests {
    @Autowired MockMvc mockMvc;
    @Autowired BookingRepository bookingRepository;
    @Autowired RepairJobRepository repairJobRepository;

    @Test
    void returnsOnlyBookingsAndRepairProgressForAuthenticatedCustomer() throws Exception {
        UUID customerId = UUID.randomUUID();
        Booking owned = createBooking(customerId, UUID.randomUUID());
        RepairJob job = repairJobRepository.saveAndFlush(
                RepairJob.create(owned, "REPAIR_IN_PROGRESS"));
        createBooking(UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(get("/api/v1/bookings/customer")
                        .header("X-Authenticated-Customer-Id", customerId.toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bookingId").value(owned.getId().toString()))
                .andExpect(jsonPath("$[0].providerId").value(owned.getProviderId().toString()))
                .andExpect(jsonPath("$[0].repairJob.repairJobId").value(job.getId().toString()))
                .andExpect(jsonPath("$[0].repairJob.status").value("REPAIR_IN_PROGRESS"));
    }

    @Test
    void rejectsCustomerBookingQueryWithoutGatewayIdentityHeader() throws Exception {
        mockMvc.perform(get("/api/v1/bookings/customer"))
                .andExpect(status().isUnauthorized());
    }

    private Booking createBooking(UUID customerId, UUID providerId) {
        Booking booking = Booking.create();
        booking.setCustomerId(customerId);
        booking.setRepairRequestId(UUID.randomUUID());
        booking.setQuotationId(UUID.randomUUID());
        booking.setProviderId(providerId);
        booking.setStatus("BOOKING_CONFIRMED");
        return bookingRepository.saveAndFlush(booking);
    }
}
