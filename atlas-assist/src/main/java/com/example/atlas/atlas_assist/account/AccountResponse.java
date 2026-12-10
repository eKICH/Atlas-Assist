package com.example.atlas.atlas_assist.account;

public record AccountResponse(String accountNumber, String holderName, AccountStatus status) {

    static AccountResponse from(Account account) {
        return new AccountResponse(
                account.getAccountNumber(), account.getHolderName(), account.getStatus());
    }

}
