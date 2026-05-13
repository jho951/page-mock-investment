package com.paymentservice.app.domain.reconciliation.repository;

import com.paymentservice.app.domain.reconciliation.entity.ReconciliationResultEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationResultRepository extends JpaRepository<ReconciliationResultEntity, Long> {

    List<ReconciliationResultEntity> findByFileIdOrderByCreatedAtAscIdAsc(Long fileId);
}
