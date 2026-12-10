package com.example.atlas.atlas_assist.integration;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class HttpNotifier implements Notifier {

    private final RestClient client;

    public HttpNotifier(RestClient client) {
        this.client = client;
    }

    @Override
    public void caseCreated(CaseNotification notification) {
        try {
            client.post()
                    .uri("/notifications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(notification)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new NotificationException("Notification delivery failed", e);
        }
    }
}
