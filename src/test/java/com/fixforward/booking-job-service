package com.fixforward.bookingjob;

import com.fixforward.bookingjob.booking.Booking;
import com.fixforward.bookingjob.booking.BookingRepository;
import com.fixforward.bookingjob.booking.ProviderIdentityClient;
import com.fixforward.bookingjob.repairjob.RepairJob;
import com.fixforward.bookingjob.repairjob.RepairJobRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import java.time.LocalDate;

import static org.mockito.Mockito.when;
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
    @MockitoBean ProviderIdentityClient providerIdentityClient;

    @Test
    void returnsOnlyBookingsAndJobsForAuthenticatedProvider() throws Exception {
        UUID providerId = UUID.randomUUID();
        UUID otherProviderId = UUID.randomUUID();
        when(providerIdentityClient.getProviderId("Bearer provider-token")).thenReturn(providerId);
        Booking owned = createBooking(providerId);
        RepairJob job = repairJobRepository.saveAndFlush(
                RepairJob.create(owned, "BOOKING_CONFIRMED"));
        createBooking(otherProviderId);

        mockMvc.perform(get("/api/v1/bookings/provider")
                        .header("Authorization", "Bearer provider-token")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bookingId").value(owned.getId().toString()))
                .andExpect(jsonPath("$[0].repairJob.repairJobId").value(job.getId().toString()))
                .andExpect(jsonPath("$[0].repairJob.status").value("BOOKING_CONFIRMED"));
    }

    @Test
    void rejectsMissingProviderToken() throws Exception {
        mockMvc.perform(get("/api/v1/bookings/provider"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsMalformedProviderToken() throws Exception {
        when(providerIdentityClient.getProviderId("not-a-bearer-token"))
                .thenThrow(new IllegalArgumentException("A bearer access token is required"));
        mockMvc.perform(get("/api/v1/bookings/provider")
                        .header("Authorization", "not-a-bearer-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsEmptyListWhenProviderHasNoBookings() throws Exception {
        UUID providerId = UUID.randomUUID();
        when(providerIdentityClient.getProviderId("Bearer provider-token")).thenReturn(providerId);
        mockMvc.perform(get("/api/v1/bookings/provider")
                        .header("Authorization", "Bearer provider-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }


    @Test
    void providerCanScheduleOnlyItsOwnBooking() throws Exception {
        UUID providerId = UUID.randomUUID();
        when(providerIdentityClient.getProviderId("Bearer provider-token")).thenReturn(providerId);
        Booking owned = createBooking(providerId);
        Booking other = createBooking(UUID.randomUUID());
        String body = "{\"appointmentDate\":\"" + LocalDate.now().plusDays(2)
                + "\",\"timeSlot\":\"09:00-11:00\"}";

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                        "/api/v1/bookings/" + owned.getId() + "/appointment")
                        .header("Authorization", "Bearer provider-token")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                        "/api/v1/bookings/" + other.getId() + "/appointment")
                        .header("Authorization", "Bearer provider-token")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound());
    }

    @Test
    void providerCanAssignTechnicianOnlyToItsOwnBooking() throws Exception {
        UUID providerId = UUID.randomUUID();
        when(providerIdentityClient.getProviderId("Bearer provider-token")).thenReturn(providerId);
        Booking other = createBooking(UUID.randomUUID());
        String body = "{\"technicianId\":\"" + UUID.randomUUID() + "\"}";

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                        "/api/v1/bookings/" + other.getId() + "/technician")
                        .header("Authorization", "Bearer provider-token")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsMissingProviderTokenWhenSchedulingAppointment() throws Exception {
        Booking booking = createBooking(UUID.randomUUID());
        String body = "{\"appointmentDate\":\"" + LocalDate.now().plusDays(2)
                + "\",\"timeSlot\":\"09:00-11:00\"}";
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                        "/api/v1/bookings/" + booking.getId() + "/appointment")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsOnlyBookingsAndRepairProgressForAuthenticatedCustomer() throws Exception {
        UUID customerId = UUID.randomUUID();
        Booking owned = createBookingForCustomer(customerId);
        RepairJob job = repairJobRepository.saveAndFlush(
                RepairJob.create(owned, "REPAIR_IN_PROGRESS"));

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

    private Booking createBookingForCustomer(UUID customerId) {
        Booking booking = Booking.create();
        booking.setCustomerId(customerId);
        booking.setRepairRequestId(UUID.randomUUID());
        booking.setQuotationId(UUID.randomUUID());
        booking.setProviderId(UUID.randomUUID());
        booking.setStatus("BOOKING_CONFIRMED");
        return bookingRepository.saveAndFlush(booking);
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
