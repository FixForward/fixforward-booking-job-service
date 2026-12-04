package com.fixforward.bookingjob;

import com.fixforward.bookingjob.booking.Booking;
import com.fixforward.bookingjob.booking.BookingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class BookingJobServiceApplicationTests {

    @Autowired
    private BookingRepository bookingRepository;

    @Test
    void contextLoads() {
    }

    @Test
    @Transactional
    void persistsBookingWithExternalServiceReferences() {
        Booking booking = new Booking();
        booking.setCustomerId(UUID.randomUUID());
        booking.setRepairRequestId(UUID.randomUUID());
        booking.setQuotationId(UUID.randomUUID());
        booking.setProviderId(UUID.randomUUID());
        booking.setAppointmentDate(LocalDate.of(2027, 1, 15));
        booking.setTimeSlot("10:00-12:00");
        booking.setStatus("TEST_STATUS");

        Booking saved = bookingRepository.saveAndFlush(booking);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCustomerId()).isEqualTo(booking.getCustomerId());
        assertThat(saved.getRepairRequestId()).isEqualTo(booking.getRepairRequestId());
        assertThat(saved.getQuotationId()).isEqualTo(booking.getQuotationId());
        assertThat(saved.getProviderId()).isEqualTo(booking.getProviderId());
        assertThat(saved.getStatus()).isEqualTo("TEST_STATUS");
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
    }
}
