package com.paymentservice.app.domain.settlement.repository;

import com.paymentservice.app.domain.settlement.entity.SettlementEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SettlementRepository extends JpaRepository<SettlementEntity, String> {

    Optional<SettlementEntity> findByMerchantIdAndSettlementDate(String merchantId, LocalDate settlementDate);

    @Query("""
        select s
        from SettlementEntity s
        where (:merchantId is null or s.merchantId = :merchantId)
          and (:settlementDate is null or s.settlementDate = :settlementDate)
        order by s.settlementDate desc, s.createdAt desc
        """)
    List<SettlementEntity> findByFilters(
        @Param("merchantId") String merchantId,
        @Param("settlementDate") LocalDate settlementDate
    );
}
