package com.example.atlas.atlas_assist.supportcase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.atlas.atlas_assist.common.ConflictException;
import com.example.atlas.atlas_assist.common.ResourceNotFoundException;
import com.example.atlas.atlas_assist.common.UnprocessableException;
import com.example.atlas.atlas_assist.integration.NotificationException;
import com.example.atlas.atlas_assist.integration.Notifier;
import com.example.atlas.atlas_assist.investigation.InvestigationOutcome;
import com.example.atlas.atlas_assist.investigation.InvestigationRepository;
import com.example.atlas.atlas_assist.investigation.PaymentInvestigation;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SupportCaseServiceTest {

    private static final String TENANT = "tenant-a";
    private static final String KEY = "key-12345678";
    private static final UUID INVESTIGATION_ID = UUID.randomUUID();
    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final CreateCaseRequest REQUEST = new CreateCaseRequest(INVESTIGATION_ID, "customer called");

    @Mock
    SupportCaseRepository repository;
    @Mock
    InvestigationRepository investigationRepository;
    @Mock
    Notifier notifier;
    @InjectMocks
    SupportCaseService service;

    private void stubEligibleInvestigation() {
        when(investigationRepository.findByIdAndTenantId(INVESTIGATION_ID, TENANT)).thenReturn(Optional.of(
                new PaymentInvestigation(TENANT, ACCOUNT_ID, "PAY-X-1", InvestigationOutcome.NOT_FOUND)));
    }

    private void stubSuccessfulInsert() {
        when(repository.saveAndFlush(any(SupportCase.class))).thenAnswer(invocation -> {
            SupportCase saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });
    }

    private SupportCase existingCase(CreateCaseRequest request) {
        SupportCase existing = new SupportCase(TENANT, INVESTIGATION_ID, ACCOUNT_ID, "PAY-X-1",
                CaseType.MISSING_PAYMENT, "customer called", KEY, SupportCaseService.requestHash(request));
        ReflectionTestUtils.setField(existing, "id", UUID.randomUUID());
        return existing;
    }

    @Test
    void newKey_createsCase_andNotifies() {
        when(repository.findByTenantIdAndIdempotencyKey(TENANT, KEY)).thenReturn(Optional.empty());
        stubEligibleInvestigation();
        stubSuccessfulInsert();

        SupportCaseService.CreateResult result = service.create(TENANT, KEY, REQUEST);

        assertThat(result.created()).isTrue();
        assertThat(result.response().caseType()).isEqualTo(CaseType.MISSING_PAYMENT);
        assertThat(result.response().notificationStatus()).isEqualTo(NotificationStatus.SENT);
        verify(notifier).caseCreated(any());
        verify(repository).updateNotificationStatus(any(), eq(TENANT), eq(NotificationStatus.SENT));
    }

    @Test
    void notificationFailure_doesNotLoseTheCase() {
        when(repository.findByTenantIdAndIdempotencyKey(TENANT, KEY)).thenReturn(Optional.empty());
        stubEligibleInvestigation();
        stubSuccessfulInsert();
        doThrow(new NotificationException("down")).when(notifier).caseCreated(any());

        SupportCaseService.CreateResult result = service.create(TENANT, KEY, REQUEST);

        assertThat(result.created()).isTrue();
        assertThat(result.response().notificationStatus()).isEqualTo(NotificationStatus.FAILED);
        verify(repository).updateNotificationStatus(any(), eq(TENANT), eq(NotificationStatus.FAILED));
    }

    @Test
    void ineligibleInvestigation_isRejected_andNothingIsSaved() {
        when(repository.findByTenantIdAndIdempotencyKey(TENANT, KEY)).thenReturn(Optional.empty());
        when(investigationRepository.findByIdAndTenantId(INVESTIGATION_ID, TENANT)).thenReturn(Optional.of(
                new PaymentInvestigation(TENANT, ACCOUNT_ID, "PAY-X-1", InvestigationOutcome.PENDING)));

        assertThatThrownBy(() -> service.create(TENANT, KEY, REQUEST))
                .isInstanceOf(UnprocessableException.class);

        verify(repository, never()).saveAndFlush(any());
        verify(notifier, never()).caseCreated(any());
    }

    @Test
    void unknownOrForeignInvestigation_isNotFound() {
        when(repository.findByTenantIdAndIdempotencyKey(TENANT, KEY)).thenReturn(Optional.empty());
        when(investigationRepository.findByIdAndTenantId(INVESTIGATION_ID, TENANT)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(TENANT, KEY, REQUEST))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void retryWithSameKeyAndPayload_returnsTheExistingCase_withoutInsertOrNotify() {
        SupportCase existing = existingCase(REQUEST);
        when(repository.findByTenantIdAndIdempotencyKey(TENANT, KEY)).thenReturn(Optional.of(existing));

        SupportCaseService.CreateResult result = service.create(TENANT, KEY, REQUEST);

        assertThat(result.created()).isFalse();
        assertThat(result.response().caseId()).isEqualTo(existing.getId());
        verify(repository, never()).saveAndFlush(any());
        verify(notifier, never()).caseCreated(any());
    }

    @Test
    void sameKeyWithChangedPayload_isConflict() {
        when(repository.findByTenantIdAndIdempotencyKey(TENANT, KEY)).thenReturn(Optional.of(existingCase(REQUEST)));
        CreateCaseRequest changed = new CreateCaseRequest(INVESTIGATION_ID, "a different note");

        assertThatThrownBy(() -> service.create(TENANT, KEY, changed))
                .isInstanceOf(ConflictException.class);

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void lostRace_withSamePayload_returnsTheWinnersCase() {
        SupportCase winner = existingCase(REQUEST);
        when(repository.findByTenantIdAndIdempotencyKey(TENANT, KEY))
                .thenReturn(Optional.empty(), Optional.of(winner));
        stubEligibleInvestigation();
        when(repository.saveAndFlush(any(SupportCase.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        SupportCaseService.CreateResult result = service.create(TENANT, KEY, REQUEST);

        assertThat(result.created()).isFalse();
        assertThat(result.response().caseId()).isEqualTo(winner.getId());
        verify(notifier, never()).caseCreated(any());
    }

    @Test
    void differentKeyForAnInvestigationThatAlreadyHasACase_isConflict() {
        when(repository.findByTenantIdAndIdempotencyKey(TENANT, KEY)).thenReturn(Optional.empty());
        stubEligibleInvestigation();
        when(repository.saveAndFlush(any(SupportCase.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatThrownBy(() -> service.create(TENANT, KEY, REQUEST))
                .isInstanceOf(ConflictException.class);
    }
}
