package com.evgrid.payment.repository;

import com.evgrid.payment.domain.PaymentRecord;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRecordRepository extends JpaRepository<PaymentRecord, UUID> {
    Optional<PaymentRecord> findBySessionId(UUID sessionId);
    Optional<PaymentRecord> findByIdempotencyKey(String idempotencyKey);
    List<PaymentRecord> findByUserIdOrderByCreatedAtDesc(String userId);
    List<PaymentRecord> findAllByOrderByCreatedAtDesc();
}
