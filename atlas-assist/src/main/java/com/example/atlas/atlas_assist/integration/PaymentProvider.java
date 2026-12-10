package com.example.atlas.atlas_assist.integration;

public interface PaymentProvider {

    /**
     * Returns the payment's state, or throws ProviderUnavailableException if it
     * cannot be determined.
     */
    ProviderPayment lookup(String accountNumber, String reference);

}
