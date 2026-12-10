package com.example.atlas.atlas_assist.investigation;

import com.example.atlas.atlas_assist.security.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payment-investigations")
public class InvestigationController {

    private final InvestigationService investigationService;

    public InvestigationController(InvestigationService investigationService) {
        this.investigationService = investigationService;
    }

    @PostMapping
    @Operation(summary = "Investigate an account's payment reference using the payment provider")
    public InvestigationResponse investigate(@Valid @RequestBody InvestigationRequest request) {
        return investigationService.investigate(TenantContext.require(), request);
    }

}
