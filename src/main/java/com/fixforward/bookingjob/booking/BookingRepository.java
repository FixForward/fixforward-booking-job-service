package com.fixforward.bookingjob.booking;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    java.util.List<Booking> findAllByProviderIdOrderByCreatedAtDesc(UUID providerId);

    java.util.List<Booking> findAllByCustomerIdOrderByCreatedAtDesc(UUID customerId);

    boolean existsByQuotationId(UUID quotationId);

    java.util.Optional<Booking> findByQuotationId(UUID quotationId);
}
