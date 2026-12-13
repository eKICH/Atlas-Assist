package com.example.atlas.atlas_assist.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class HttpPaymentProviderTimeoutTest {

    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    private int startServer(long delayMs) throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/payments", exchange -> {
            try {
                Thread.sleep(delayMs);
                byte[] body = "{\"reference\":\"PAY-OK-1\",\"status\":\"APPLIED\",\"token\":\"TKN-1\"}"
                        .getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException ignored) {
                // the client may already have given up
            } finally {
                exchange.close();
            }
        });
        server.start();
        return server.getAddress().getPort();
    }

    private HttpPaymentProvider providerOn(int port, int readTimeoutMs) {
        ProviderProperties properties = new ProviderProperties("http://localhost:" + port, 500, readTimeoutMs);
        RestClient client = new ProviderClientConfig().providerRestClient(RestClient.builder(), properties);
        return new HttpPaymentProvider(client);
    }

    @Test
    void slowProvider_timesOutQuickly_andIsReportedUnavailable() throws Exception {
        HttpPaymentProvider provider = providerOn(startServer(1500), 300);

        long started = System.nanoTime();
        assertThatThrownBy(() -> provider.lookup("ACC-1001", "PAY-OK-1"))
                .isInstanceOf(ProviderUnavailableException.class);
        long elapsedMs = (System.nanoTime() - started) / 1_000_000;

        assertThat(elapsedMs).isLessThan(1200);
    }

    @Test
    void fastProvider_isReadNormally() throws Exception {
        HttpPaymentProvider provider = providerOn(startServer(0), 2000);

        ProviderPayment payment = provider.lookup("ACC-1001", "PAY-OK-1");

        assertThat(payment.status()).isEqualTo(ProviderStatus.APPLIED);
        assertThat(payment.token()).isEqualTo("TKN-1");
    }

    @Test
    void stoppedProvider_isReportedUnavailable() throws Exception {
        int port = startServer(0);
        server.stop(0);
        HttpPaymentProvider provider = providerOn(port, 2000);

        assertThatThrownBy(() -> provider.lookup("ACC-1001", "PAY-OK-1"))
                .isInstanceOf(ProviderUnavailableException.class);
    }
}
