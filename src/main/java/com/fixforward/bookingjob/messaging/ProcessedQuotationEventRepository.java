package com.fixforward.bookingjob.messaging;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ProcessedQuotationEventRepository extends JpaRepository<ProcessedQuotationEvent, UUID> { }
