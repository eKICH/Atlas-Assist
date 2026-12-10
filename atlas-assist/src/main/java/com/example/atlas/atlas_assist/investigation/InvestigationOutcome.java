package com.example.atlas.atlas_assist.investigation;

import com.example.atlas.atlas_assist.supportcase.CaseType;

public enum InvestigationOutcome {

    APPLIED_WITH_TOKEN(null,
            "Payment applied. Share the existing token with the customer."),
    APPLIED_NO_TOKEN(CaseType.REVIEW,
            "Payment applied but no token is available. A review case can be opened."),
    PENDING(null,
            "Payment is still pending. Ask the customer to wait and check again later."),
    REVERSED(CaseType.REVIEW,
            "Payment was reversed and no token was issued. A review case can be opened."),
    NOT_FOUND(CaseType.MISSING_PAYMENT,
            "No payment was found for this reference. A missing-payment case can be opened."),
    PROVIDER_UNAVAILABLE(null,
            "The payment provider is unavailable right now. Please retry shortly. "
                    + "The payment has not been reported missing.");

    private final CaseType suggestedCaseType;
    private final String advice;

    InvestigationOutcome(CaseType suggestedCaseType, String advice) {
        this.suggestedCaseType = suggestedCaseType;
        this.advice = advice;
    }

    public CaseType suggestedCaseType() {
        return suggestedCaseType;
    }

    public boolean caseEligible() {
        return suggestedCaseType != null;
    }

    public String advice() {
        return advice;
    }
}
