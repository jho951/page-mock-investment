package com.paymentservice.app.domain.payment.repository;

import com.paymentservice.app.domain.payment.entity.PaymentEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentEventRepository extends JpaRepository<PaymentEventEntity, Long> {
}
