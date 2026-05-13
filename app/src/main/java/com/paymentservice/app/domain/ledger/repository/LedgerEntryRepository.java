package com.paymentservice.app.domain.ledger.repository;

import com.paymentservice.app.domain.ledger.constant.LedgerReason;
import com.paymentservice.app.domain.ledger.entity.LedgerEntryEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntryEntity, Long> {

    @Query("""
        select l
        from LedgerEntryEntity l
        where (:referenceType is null or l.referenceType = :referenceType)
          and (:referenceId is null or l.referenceId = :referenceId)
          and (:reason is null or l.reason = :reason)
        order by l.createdAt asc, l.id asc
        """)
    List<LedgerEntryEntity> findByFilters(
        @Param("referenceType") String referenceType,
        @Param("referenceId") String referenceId,
        @Param("reason") LedgerReason reason
    );

    List<LedgerEntryEntity> findByReferenceTypeAndReferenceIdAndReasonOrderByCreatedAtAscIdAsc(
        String referenceType,
        String referenceId,
        LedgerReason reason
    );
}
