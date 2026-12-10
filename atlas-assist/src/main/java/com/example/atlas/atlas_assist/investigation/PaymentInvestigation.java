package com.example.atlas.atlas_assist.investigation;

import com.example.atlas.atlas_assist.supportcase.CaseType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_investigations")
public class PaymentInvestigation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private String tenantId;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "payment_reference", nullable = false, updatable = false)
    private String paymentReference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private InvestigationOutcome outcome;

    @Column(name = "case_eligible", nullable = false, updatable = false)
    private boolean caseEligible;

    @Enumerated(EnumType.STRING)
    @Column(name = "suggested_case_type", updatable = false)
    private CaseType suggestedCaseType;

    @Column(nullable = false, updatable = false)
    private String advice;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected PaymentInvestigation() {
    } // required by JPA

    public PaymentInvestigation(String tenantId, UUID accountId, String paymentReference,
            InvestigationOutcome outcome) {
        this.tenantId = tenantId;
        this.accountId = accountId;
        this.paymentReference = paymentReference;
        this.outcome = outcome;
        this.caseEligible = outcome.caseEligible();
        this.suggestedCaseType = outcome.suggestedCaseType();
        this.advice = outcome.advice();
    }

    public UUID getId() {
        return id;
    }

    public String getTenantId() {
        return tenantId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public InvestigationOutcome getOutcome() {
        return outcome;
    }

    public boolean isCaseEligible() {
        return caseEligible;
    }

    public CaseType getSuggestedCaseType() {
        return suggestedCaseType;
    }

    public String getAdvice() {
        return advice;
    }

}
