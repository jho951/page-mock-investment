package com.paymentservice.app.domain.settlement.repository;

import com.paymentservice.app.domain.settlement.entity.SettlementItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SettlementItemRepository extends JpaRepository<SettlementItemEntity, Long> {
}
