package com.example.atlas.atlas_assist.account;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private String tenantId;

    @Column(name = "account_number", nullable = false, updatable = false)
    private String accountNumber;

    @Column(name = "holder_name", nullable = false)
    private String holderName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountStatus status;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected Account() {} // required by JPA

    public Account(String tenantId, String accountNumber, String holderName, AccountStatus status) {
        this.tenantId = tenantId;
        this.accountNumber = accountNumber;
        this.holderName = holderName;
        this.status = status;
    }

    public UUID getId() { return id; }
    public String getTenantId() { return tenantId; }
    public String getAccountNumber() { return accountNumber; }
    public String getHolderName() { return holderName; }
    public AccountStatus getStatus() { return status; }

}
