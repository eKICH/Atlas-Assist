package com.example.atlas.atlas_assist.integration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class HttpPaymentProvider implements PaymentProvider {

    private static final Logger log = LoggerFactory.getLogger(HttpPaymentProvider.class);

    private final RestClient client;

    public HttpPaymentProvider(RestClient client) {
        this.client = client;
    }

    record ProviderResponse(String reference, String status, String token) {
    }

    @Override
    public ProviderPayment lookup(String accountNumber, String reference) {
        try {
            ProviderResponse body = client.get()
                    .uri("/payments/{reference}?accountNumber={account}", reference, accountNumber)
                    .retrieve()
                    .body(ProviderResponse.class);
            return toPayment(body);
        } catch (HttpClientErrorException.NotFound e) {
            return new ProviderPayment(ProviderStatus.NOT_FOUND, null);
        } catch (RestClientException e) {
            // Timeouts, connection refused, 5xx, other 4xx and unreadable bodies all land
            // here.
            log.warn("Payment provider call failed: {}", e.getClass().getSimpleName());
            throw new ProviderUnavailableException("Payment provider call failed", e);
        }
    }

    private ProviderPayment toPayment(ProviderResponse body) {
        if (body == null || body.status() == null) {
            throw new ProviderUnavailableException("Empty provider response");
        }
        try {
            return new ProviderPayment(ProviderStatus.valueOf(body.status()), body.token());
        } catch (IllegalArgumentException e) {
            throw new ProviderUnavailableException("Unknown provider status", e);
        }
    }

}
