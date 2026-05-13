package com.paymentservice.app.domain.payment.repository;

import com.paymentservice.app.domain.payment.entity.IdempotencyKeyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKeyEntity, String> {
}
