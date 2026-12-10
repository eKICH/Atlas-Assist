package com.example.atlas.atlas_assist.account;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

public interface AccountRepository extends Repository<Account, UUID> {

    Optional<Account> findByTenantIdAndAccountNumber(String tenantId, String accountNumber);
    
}
