package com.example.atlas.atlas_assist.supportcase;

import com.example.atlas.atlas_assist.common.ConflictException;
import com.example.atlas.atlas_assist.common.PageResponse;
import com.example.atlas.atlas_assist.common.ResourceNotFoundException;
import com.example.atlas.atlas_assist.common.UnprocessableException;
import com.example.atlas.atlas_assist.integration.CaseNotification;
import com.example.atlas.atlas_assist.integration.Notifier;
import com.example.atlas.atlas_assist.investigation.InvestigationRepository;
import com.example.atlas.atlas_assist.investigation.PaymentInvestigation;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
public class SupportCaseService {

    private static final Logger log = LoggerFactory.getLogger(SupportCaseService.class);

    public record CreateResult(CaseResponse response, boolean created) {
    }

    private final SupportCaseRepository repository;
    private final InvestigationRepository investigationRepository;
    private final Notifier notifier;

    public SupportCaseService(SupportCaseRepository repository,
            InvestigationRepository investigationRepository,
            Notifier notifier) {
        this.repository = repository;
        this.investigationRepository = investigationRepository;
        this.notifier = notifier;
    }

    // Deliberately NOT @Transactional: after a unique violation the re-read must
    // run in a fresh transaction.
    public CreateResult create(String tenantId, String idempotencyKey, CreateCaseRequest request) {
        String hash = requestHash(request);

        Optional<SupportCase> existing = repository.findByTenantIdAndIdempotencyKey(tenantId, idempotencyKey);
        if (existing.isPresent()) {
            return replay(existing.get(), hash);
        }

        PaymentInvestigation investigation = investigationRepository
                .findByIdAndTenantId(request.investigationId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found"));
        if (!investigation.isCaseEligible()) {
            throw new UnprocessableException(
                    "This investigation is not eligible for a support case: " + investigation.getAdvice());
        }

        SupportCase created;
        try {
            created = repository.saveAndFlush(new SupportCase(
                    tenantId, request.investigationId(), investigation.getAccountId(),
                    investigation.getPaymentReference(), investigation.getSuggestedCaseType(),
                    normalizedNote(request), idempotencyKey, hash));
        } catch (DataIntegrityViolationException e) {
            // Lost a race (or the investigation already has a case). Re-read the winner.
            log.info("Insert rejected by a unique constraint; re-reading by idempotency key");
            return repository.findByTenantIdAndIdempotencyKey(tenantId, idempotencyKey)
                    .map(found -> replay(found, hash))
                    .orElseThrow(() -> new ConflictException(
                            "A support case already exists for this investigation"));
        }

        NotificationStatus notificationStatus = notifyBestEffort(created, tenantId);
        repository.updateNotificationStatus(created.getId(), tenantId, notificationStatus);
        created.setNotificationStatus(notificationStatus);

        log.info("Case created tenant={} case={} type={} notification={}",
                tenantId, created.getId(), created.getCaseType(), notificationStatus);
        return new CreateResult(CaseResponse.from(created), true);
    }

    public CaseResponse get(String tenantId, UUID id) {
        return repository.findByIdAndTenantId(id, tenantId)
                .map(CaseResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Support case not found"));
    }

    public PageResponse<CaseResponse> list(String tenantId, int page, int size) {
        Sort newestFirst = Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));
        return PageResponse.from(
                repository.findByTenantId(tenantId, PageRequest.of(page, size, newestFirst))
                        .map(CaseResponse::from));
    }

    private CreateResult replay(SupportCase existing, String hash) {
        if (!existing.getRequestHash().equals(hash)) {
            throw new ConflictException("Idempotency-Key was already used with a different request");
        }
        return new CreateResult(CaseResponse.from(existing), false);
    }

    private NotificationStatus notifyBestEffort(SupportCase created, String tenantId) {
        try {
            notifier.caseCreated(new CaseNotification(
                    created.getId(), tenantId, created.getCaseType().name(), created.getPaymentReference()));
            return NotificationStatus.SENT;
        } catch (RuntimeException e) {
            log.warn("Notification failed for case {}: {}", created.getId(), e.getClass().getSimpleName());
            return NotificationStatus.FAILED;
        }
    }

    private static String normalizedNote(CreateCaseRequest request) {
        if (request.note() == null || request.note().isBlank()) {
            return null;
        }
        return request.note().trim();
    }

    static String requestHash(CreateCaseRequest request) {
        String note = normalizedNote(request);
        String canonical = request.investigationId() + "\n" + (note == null ? "" : note);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
