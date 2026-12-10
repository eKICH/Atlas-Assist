package com.example.atlas.atlas_assist.investigation;

import com.example.atlas.atlas_assist.account.AccountService;
import com.example.atlas.atlas_assist.common.Masking;
import com.example.atlas.atlas_assist.integration.PaymentProvider;
import com.example.atlas.atlas_assist.integration.ProviderPayment;
import com.example.atlas.atlas_assist.integration.ProviderUnavailableException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class InvestigationService {

    private static final Logger log = LoggerFactory.getLogger(InvestigationService.class);

    private final AccountService accountService;
    private final PaymentProvider paymentProvider;
    private final InvestigationRepository repository;

    public InvestigationService(AccountService accountService, PaymentProvider paymentProvider,
            InvestigationRepository repository) {
        this.accountService = accountService;
        this.paymentProvider = paymentProvider;
        this.repository = repository;
    }

    // Deliberately NOT @Transactional: no database connection is held during the
    // HTTP call.
    public InvestigationResponse investigate(String tenantId, InvestigationRequest request) {
        UUID accountId = accountService.requireAccountId(tenantId, request.accountNumber());

        InvestigationOutcome outcome;
        String token = null;
        try {
            ProviderPayment payment = paymentProvider.lookup(request.accountNumber(), request.paymentReference());
            outcome = toOutcome(payment);
            if (outcome == InvestigationOutcome.APPLIED_WITH_TOKEN) {
                token = payment.token();
            }
        } catch (ProviderUnavailableException e) {
            outcome = InvestigationOutcome.PROVIDER_UNAVAILABLE;
        }

        PaymentInvestigation saved = repository.save(new PaymentInvestigation(
                tenantId, accountId, request.paymentReference(), outcome));

        log.info("Investigation tenant={} account={} reference={} outcome={}",
                tenantId, Masking.account(request.accountNumber()),
                request.paymentReference(), outcome);
        return InvestigationResponse.from(saved, request.accountNumber(), token);
    }

    static InvestigationOutcome toOutcome(ProviderPayment payment) {
        return switch (payment.status()) {
            case APPLIED -> hasText(payment.token())
                    ? InvestigationOutcome.APPLIED_WITH_TOKEN
                    : InvestigationOutcome.APPLIED_NO_TOKEN;
            case PENDING -> InvestigationOutcome.PENDING;
            case REVERSED -> InvestigationOutcome.REVERSED;
            case NOT_FOUND -> InvestigationOutcome.NOT_FOUND;
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
