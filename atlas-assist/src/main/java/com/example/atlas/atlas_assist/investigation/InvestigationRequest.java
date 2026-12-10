package com.example.atlas.atlas_assist.investigation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record InvestigationRequest(@NotBlank @Pattern(regexp = "^[A-Za-z0-9-]{3,32}$") String accountNumber,
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{3,64}$") String paymentReference) {}
