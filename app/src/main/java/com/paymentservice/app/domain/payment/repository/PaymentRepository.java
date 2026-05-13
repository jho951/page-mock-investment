package com.paymentservice.app.domain.payment.repository;

import com.paymentservice.app.domain.payment.constant.PaymentStatus;
import com.paymentservice.app.domain.payment.entity.PaymentEntity;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<PaymentEntity, String> {

    @Query("""
        select p
        from PaymentEntity p
        where (:merchantId is null or p.merchantId = :merchantId)
          and (:orderId is null or p.orderId = :orderId)
          and (:status is null or p.status = :status)
        order by p.createdAt desc
        """)
    List<PaymentEntity> findByFilters(
        @Param("merchantId") String merchantId,
        @Param("orderId") String orderId,
        @Param("status") PaymentStatus status
    );

    @Query("""
        select p
        from PaymentEntity p
        where p.capturedAt >= :start
          and p.capturedAt < :end
        order by p.createdAt asc
        """)
    List<PaymentEntity> findCapturedBetween(@Param("start") Instant start, @Param("end") Instant end);

    @Query("""
        select p
        from PaymentEntity p
        where p.refundedAt >= :start
          and p.refundedAt < :end
        order by p.createdAt asc
        """)
    List<PaymentEntity> findRefundedBetween(@Param("start") Instant start, @Param("end") Instant end);

    @Query("""
        select p
        from PaymentEntity p
        where p.approvedAt >= :start
          and p.approvedAt < :end
        order by p.createdAt asc
        """)
    List<PaymentEntity> findApprovedBetween(@Param("start") Instant start, @Param("end") Instant end);
}
