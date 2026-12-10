package com.example.atlas.atlas_assist.integration;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import java.io.IOException;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class HttpNotifierTest {

    private static final CaseNotification NOTIFICATION = new CaseNotification(UUID.randomUUID(), "tenant-a",
            "MISSING_PAYMENT", "PAY-X-1");

    private MockRestServiceServer server;
    private HttpNotifier notifier;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://provider.test");
        server = MockRestServiceServer.bindTo(builder).build();
        notifier = new HttpNotifier(builder.build());
    }

    @Test
    void accepted_isSuccess() {
        server.expect(requestTo("http://provider.test/notifications"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.ACCEPTED));

        assertThatCode(() -> notifier.caseCreated(NOTIFICATION)).doesNotThrowAnyException();
        server.verify();
    }

    @Test
    void serverError_throwsNotificationException() {
        server.expect(requestTo("http://provider.test/notifications")).andRespond(withServerError());

        assertThatThrownBy(() -> notifier.caseCreated(NOTIFICATION))
                .isInstanceOf(NotificationException.class);
    }

    @Test
    void connectionFailure_throwsNotificationException() {
        server.expect(requestTo("http://provider.test/notifications"))
                .andRespond(withException(new IOException("Connection refused")));

        assertThatThrownBy(() -> notifier.caseCreated(NOTIFICATION))
                .isInstanceOf(NotificationException.class);
    }
}
