package com.example.atlas.atlas_assist.account;

import com.example.atlas.atlas_assist.common.Masking;
import com.example.atlas.atlas_assist.common.ResourceNotFoundException;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    private final AccountRepository accountRepository;

    public AccountService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(String tenantId, String accountNumber) {
        log.info("Account lookup tenant={} account={}", tenantId, Masking.account(accountNumber));
        return accountRepository.findByTenantIdAndAccountNumber(tenantId, accountNumber)
                .map(AccountResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }

    @Transactional(readOnly = true)
    public UUID requireAccountId(String tenantId, String accountNumber) {
        return accountRepository.findByTenantIdAndAccountNumber(tenantId, accountNumber)
                .map(Account::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }

}
