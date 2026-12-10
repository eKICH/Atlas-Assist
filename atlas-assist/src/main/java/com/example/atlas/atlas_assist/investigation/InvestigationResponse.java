package com.example.atlas.atlas_assist.investigation;

import com.example.atlas.atlas_assist.supportcase.CaseType;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvestigationResponse(UUID investigationId,
        String accountNumber,
        String paymentReference,
        InvestigationOutcome outcome,
        boolean caseEligible,
        CaseType suggestedCaseType,
        String token,
        String advice) {

    static InvestigationResponse from(PaymentInvestigation saved, String accountNumber, String token) {
        return new InvestigationResponse(
                saved.getId(), accountNumber, saved.getPaymentReference(), saved.getOutcome(),
                saved.isCaseEligible(), saved.getSuggestedCaseType(), token, saved.getAdvice());
    }

}
