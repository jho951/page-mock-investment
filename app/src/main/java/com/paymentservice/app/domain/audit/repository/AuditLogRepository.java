package com.paymentservice.app.domain.audit.repository;

import com.paymentservice.app.domain.audit.entity.AuditLogEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLogEntity, Long> {

    @Query("""
        select a
        from AuditLogEntity a
        where (:targetType is null or a.targetType = :targetType)
          and (:targetId is null or a.targetId = :targetId)
        order by a.createdAt desc, a.id desc
        """)
    List<AuditLogEntity> findByFilters(@Param("targetType") String targetType, @Param("targetId") String targetId);
}
