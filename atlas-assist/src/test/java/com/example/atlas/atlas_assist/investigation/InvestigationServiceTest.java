package com.example.atlas.atlas_assist.investigation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.atlas.atlas_assist.account.AccountService;
import com.example.atlas.atlas_assist.common.ResourceNotFoundException;
import com.example.atlas.atlas_assist.integration.PaymentProvider;
import com.example.atlas.atlas_assist.integration.ProviderPayment;
import com.example.atlas.atlas_assist.integration.ProviderStatus;
import com.example.atlas.atlas_assist.integration.ProviderUnavailableException;
import com.example.atlas.atlas_assist.supportcase.CaseType;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public class InvestigationServiceTest {

    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final InvestigationRequest REQUEST = new InvestigationRequest("ACC-1001", "PAY-X-1");

    @Mock
    AccountService accountService;
    @Mock
    PaymentProvider provider;
    @Mock
    InvestigationRepository repository;
    @InjectMocks
    InvestigationService service;

    @BeforeEach
    void commonStubs() {
        lenient().when(accountService.requireAccountId("tenant-a", "ACC-1001")).thenReturn(ACCOUNT_ID);
        lenient().when(repository.save(any(PaymentInvestigation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private InvestigationResponse investigateWith(ProviderPayment payment) {
        when(provider.lookup("ACC-1001", "PAY-X-1")).thenReturn(payment);
        return service.investigate("tenant-a", REQUEST);
    }

    @Test
    void appliedWithToken_returnsTokenAndNoCase() {
        InvestigationResponse r = investigateWith(new ProviderPayment(ProviderStatus.APPLIED, "TKN-1"));
        assertThat(r.outcome()).isEqualTo(InvestigationOutcome.APPLIED_WITH_TOKEN);
        assertThat(r.token()).isEqualTo("TKN-1");
        assertThat(r.caseEligible()).isFalse();
    }

    @Test
    void appliedWithoutToken_allowsReviewCase() {
        InvestigationResponse r = investigateWith(new ProviderPayment(ProviderStatus.APPLIED, null));
        assertThat(r.outcome()).isEqualTo(InvestigationOutcome.APPLIED_NO_TOKEN);
        assertThat(r.caseEligible()).isTrue();
        assertThat(r.suggestedCaseType()).isEqualTo(CaseType.REVIEW);
        assertThat(r.token()).isNull();
    }

    @Test
    void appliedWithBlankToken_isTreatedAsMissing() {
        InvestigationResponse r = investigateWith(new ProviderPayment(ProviderStatus.APPLIED, "  "));
        assertThat(r.outcome()).isEqualTo(InvestigationOutcome.APPLIED_NO_TOKEN);
        assertThat(r.token()).isNull();
    }

    @Test
    void pending_advisesWaitingAndNoCase() {
        InvestigationResponse r = investigateWith(new ProviderPayment(ProviderStatus.PENDING, null));
        assertThat(r.outcome()).isEqualTo(InvestigationOutcome.PENDING);
        assertThat(r.caseEligible()).isFalse();
        assertThat(r.advice()).containsIgnoringCase("wait");
    }

    @Test
    void reversed_allowsReviewCase_andNeverReturnsAToken() {
        InvestigationResponse r = investigateWith(new ProviderPayment(ProviderStatus.REVERSED, "TKN-9"));
        assertThat(r.outcome()).isEqualTo(InvestigationOutcome.REVERSED);
        assertThat(r.suggestedCaseType()).isEqualTo(CaseType.REVIEW);
        assertThat(r.token()).isNull();
    }

    @Test
    void notFound_allowsMissingPaymentCase() {
        InvestigationResponse r = investigateWith(new ProviderPayment(ProviderStatus.NOT_FOUND, null));
        assertThat(r.outcome()).isEqualTo(InvestigationOutcome.NOT_FOUND);
        assertThat(r.suggestedCaseType()).isEqualTo(CaseType.MISSING_PAYMENT);
    }

    @Test
    void providerUnavailable_advisesRetry_andNeverReportsMissing() {
        when(provider.lookup("ACC-1001", "PAY-X-1"))
                .thenThrow(new ProviderUnavailableException("down"));

        InvestigationResponse r = service.investigate("tenant-a", REQUEST);

        assertThat(r.outcome()).isEqualTo(InvestigationOutcome.PROVIDER_UNAVAILABLE);
        assertThat(r.outcome()).isNotEqualTo(InvestigationOutcome.NOT_FOUND);
        assertThat(r.caseEligible()).isFalse();
        assertThat(r.advice()).containsIgnoringCase("retry");
    }

    @Test
    void accountOutsideTheTenant_isNotFound_andProviderIsNeverCalled() {
        when(accountService.requireAccountId("tenant-a", "ACC-1001"))
                .thenThrow(new ResourceNotFoundException("Account not found"));

        assertThatThrownBy(() -> service.investigate("tenant-a", REQUEST))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(provider);
        verify(repository, never()).save(any());
    }

    @Test
    void savedInvestigationBelongsToTheCallersTenant() {
        investigateWith(new ProviderPayment(ProviderStatus.PENDING, null));

        ArgumentCaptor<PaymentInvestigation> saved = ArgumentCaptor.forClass(PaymentInvestigation.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getTenantId()).isEqualTo("tenant-a");
        assertThat(saved.getValue().getAccountId()).isEqualTo(ACCOUNT_ID);
    }
}
