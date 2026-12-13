package com.example.atlas.atlas_assist.supportcase;

import com.example.atlas.atlas_assist.common.PageResponse;
import com.example.atlas.atlas_assist.security.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Support cases")
@RestController
@RequestMapping("/api/support-cases")
public class SupportCaseController {

    private final SupportCaseService service;

    public SupportCaseController(SupportCaseService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Create a case from an eligible investigation", description = "Send a unique Idempotency-Key (8 to 64 characters: letters, digits, dot, "
            + "underscore, hyphen). Retrying with the same key and body returns the same case. "
            + "The same key with a different body returns 409.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Case created"),
            @ApiResponse(responseCode = "200", description = "Retry: the existing case is returned"),
            @ApiResponse(responseCode = "400", description = "Invalid request or missing Idempotency-Key"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token"),
            @ApiResponse(responseCode = "404", description = "Investigation not found in the caller's tenant"),
            @ApiResponse(responseCode = "409", description = "Key reused with a different body, "
                    + "or the investigation already has a case"),
            @ApiResponse(responseCode = "422", description = "Investigation is not eligible for a case") })
    public ResponseEntity<CaseResponse> create(
            @Parameter(description = "Unique per create attempt; reuse it when retrying") @RequestHeader("Idempotency-Key") @Pattern(regexp = "^[A-Za-z0-9._-]{8,64}$") String idempotencyKey,
            @Valid @RequestBody CreateCaseRequest request) {
        SupportCaseService.CreateResult result = service.create(TenantContext.require(), idempotencyKey, request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(result.response());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Retrieve a case in the caller's tenant")
    public CaseResponse get(@PathVariable UUID id) {
        return service.get(TenantContext.require(), id);
    }

    @GetMapping
    @Operation(summary = "List the caller's tenant's cases, newest first")
    public PageResponse<CaseResponse> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(TenantContext.require(), page, size);
    }
}
