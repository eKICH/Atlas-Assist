package com.example.atlas.atlas_assist.investigation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.SocketTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.example.atlas.atlas_assist.integration.HttpPaymentProvider;
import com.example.atlas.atlas_assist.integration.ProviderPayment;
import com.example.atlas.atlas_assist.integration.ProviderStatus;
import com.example.atlas.atlas_assist.integration.ProviderUnavailableException;

public class HttpPaymentProviderTest {

    private static final String URL = "http://provider.test/payments/PAY-OK-1?accountNumber=ACC-1001";

    private MockRestServiceServer server;
    private HttpPaymentProvider provider;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://provider.test");
        server = MockRestServiceServer.bindTo(builder).build();
        provider = new HttpPaymentProvider(builder.build());
    }

    @Test
    void applied_withToken() {
        server.expect(requestTo(URL)).andRespond(withSuccess(
                "{\"reference\":\"PAY-OK-1\",\"status\":\"APPLIED\",\"token\":\"TKN-1\"}",
                MediaType.APPLICATION_JSON));

        ProviderPayment result = provider.lookup("ACC-1001", "PAY-OK-1");

        assertThat(result.status()).isEqualTo(ProviderStatus.APPLIED);
        assertThat(result.token()).isEqualTo("TKN-1");
    }

    @Test
    void explicit404_meansNotFound() {
        server.expect(requestTo(URL)).andRespond(withResourceNotFound());

        assertThat(provider.lookup("ACC-1001", "PAY-OK-1").status())
                .isEqualTo(ProviderStatus.NOT_FOUND);
    }

    @Test
    void serverError_meansUnavailable() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> provider.lookup("ACC-1001", "PAY-OK-1"))
                .isInstanceOf(ProviderUnavailableException.class);
    }

    @Test
    void timeout_meansUnavailable() {
        server.expect(requestTo(URL))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(() -> provider.lookup("ACC-1001", "PAY-OK-1"))
                .isInstanceOf(ProviderUnavailableException.class);
    }

    @Test
    void unknownStatus_meansUnavailable_notMissing() {
        server.expect(requestTo(URL)).andRespond(withSuccess(
                "{\"reference\":\"PAY-OK-1\",\"status\":\"WEIRD\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider.lookup("ACC-1001", "PAY-OK-1"))
                .isInstanceOf(ProviderUnavailableException.class);
    }

}
