package com.example.atlas.atlas_assist.investigation;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record InvestigationRequest(
                @Schema(example = "ACC-1001") @NotBlank @Pattern(regexp = "^[A-Za-z0-9-]{3,32}$") String accountNumber,
                @Schema(example = "PAY-NOTOKEN-1001") @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{3,64}$") String paymentReference) {
}
