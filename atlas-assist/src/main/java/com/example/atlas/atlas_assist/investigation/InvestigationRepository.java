package com.example.atlas.atlas_assist.investigation;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface InvestigationRepository extends Repository<PaymentInvestigation, UUID> {

    PaymentInvestigation save(PaymentInvestigation investigation);

    Optional<PaymentInvestigation> findByIdAndTenantId(UUID id, String tenantId);

}
