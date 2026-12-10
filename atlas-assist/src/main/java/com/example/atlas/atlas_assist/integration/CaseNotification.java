package com.example.atlas.atlas_assist.integration;

import java.util.UUID;

public record CaseNotification(UUID caseId, String tenantId, String caseType, String paymentReference) {}
