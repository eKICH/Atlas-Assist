package com.example.atlas.atlas_assist.supportcase;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateCaseRequest(
        @Schema(description = "The investigationId returned by POST /api/payment-investigations")
        @NotNull UUID investigationId,
        @Schema(example = "Customer called about this payment")
        @Size(max = 500) String note) {}