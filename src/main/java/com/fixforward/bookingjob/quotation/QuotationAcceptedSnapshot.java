package com.fixforward.bookingjob.quotation;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record QuotationAcceptedSnapshot(
        UUID quotationId,
        UUID repairRequestId,
        UUID customerId,
        UUID providerId,
        String currency,
        BigDecimal subtotal,
        BigDecimal tax,
        BigDecimal total,
        String status,
        Instant acceptedAt) { }
