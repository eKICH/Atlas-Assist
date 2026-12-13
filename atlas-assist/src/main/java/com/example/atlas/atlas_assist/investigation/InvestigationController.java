package com.example.atlas.atlas_assist.investigation;

import com.example.atlas.atlas_assist.security.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Payment investigations")
@RestController
@RequestMapping("/api/payment-investigations")
public class InvestigationController {

    private final InvestigationService investigationService;

    public InvestigationController(InvestigationService investigationService) {
        this.investigationService = investigationService;
    }

    @PostMapping
    @Operation(summary = "Investigate an account's payment reference using the payment provider", description = """
            Demo references: PAY-OK-* (applied, token), PAY-NOTOKEN-* (applied, no token), \
            PAY-PENDING-*, PAY-REVERSED-*, PAY-DOWN-* (provider returns 503), \
            PAY-SLOW-* (provider times out), anything else is not found.""")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Result, including PROVIDER_UNAVAILABLE"),
            @ApiResponse(responseCode = "400", description = "Invalid request"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token"),
            @ApiResponse(responseCode = "404", description = "Account not found in the caller's tenant") })
    public InvestigationResponse investigate(@Valid @RequestBody InvestigationRequest request) {
        return investigationService.investigate(TenantContext.require(), request);
    }

}
