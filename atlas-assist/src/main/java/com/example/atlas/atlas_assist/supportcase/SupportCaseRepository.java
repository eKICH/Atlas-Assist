package com.example.atlas.atlas_assist.supportcase;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface SupportCaseRepository extends Repository<SupportCase, UUID> {

    SupportCase saveAndFlush(SupportCase supportCase);

    Optional<SupportCase> findByIdAndTenantId(UUID id, String tenantId);

    Optional<SupportCase> findByTenantIdAndIdempotencyKey(String tenantId, String idempotencyKey);

    Page<SupportCase> findByTenantId(String tenantId, Pageable pageable);

    @Modifying
    @Transactional
    @Query("update SupportCase c set c.notificationStatus = :status "
            + "where c.id = :id and c.tenantId = :tenantId")
    int updateNotificationStatus(@Param("id") UUID id, @Param("tenantId") String tenantId,
            @Param("status") NotificationStatus status);
}
