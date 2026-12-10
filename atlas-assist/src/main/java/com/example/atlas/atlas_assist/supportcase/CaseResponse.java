package com.example.atlas.atlas_assist.supportcase;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CaseResponse(
        UUID caseId,
        UUID investigationId,
        String paymentReference,
        CaseType caseType,
        CaseStatus status,
        String note,
        NotificationStatus notificationStatus,
        Instant createdAt) {

    static CaseResponse from(SupportCase c) {
        return new CaseResponse(c.getId(), c.getInvestigationId(), c.getPaymentReference(),
                c.getCaseType(), c.getStatus(), c.getNote(), c.getNotificationStatus(), c.getCreatedAt());
    }
}
