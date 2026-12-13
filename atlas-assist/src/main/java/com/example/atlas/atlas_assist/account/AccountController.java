package com.example.atlas.atlas_assist.account;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.atlas.atlas_assist.security.TenantContext;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;

@Tag(name = "Accounts")
@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/{accountNumber}")
    @Operation(summary = "Find a customer account in the caller's tenant")
    public AccountResponse getAccount(
            @PathVariable @Pattern(regexp = "^[A-Za-z0-9-]{3,32}$") String accountNumber) {
        return accountService.getAccount(TenantContext.require(), accountNumber);
    }

}
