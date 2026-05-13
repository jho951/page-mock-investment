package com.paymentservice.app.domain.reconciliation.repository;

import com.paymentservice.app.domain.reconciliation.entity.ReconciliationFileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationFileRepository extends JpaRepository<ReconciliationFileEntity, Long> {
}
