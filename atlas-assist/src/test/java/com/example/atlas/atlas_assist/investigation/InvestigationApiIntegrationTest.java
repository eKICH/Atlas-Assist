package com.example.atlas.atlas_assist.investigation;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.atlas.atlas_assist.AbstractIntegrationTest;
import com.example.atlas.atlas_assist.integration.PaymentProvider;
import com.example.atlas.atlas_assist.integration.ProviderPayment;
import com.example.atlas.atlas_assist.integration.ProviderStatus;
import com.example.atlas.atlas_assist.integration.ProviderUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class InvestigationApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mvc;
    @MockitoBean
    PaymentProvider provider;

    private ResultActions investigate(String token, String json) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/payment-investigations")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, token);
        }
        return mvc.perform(request);
    }

    private static String body(String account, String reference) {
        return """
                {"accountNumber":"%s","paymentReference":"%s"}""".formatted(account, reference);
    }

    @Test
    void appliedWithToken_returnsTheExistingToken() throws Exception {
        when(provider.lookup("ACC-1001", "PAY-OK-1"))
                .thenReturn(new ProviderPayment(ProviderStatus.APPLIED, "TKN-1"));

        investigate(TOKEN_A, body("ACC-1001", "PAY-OK-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("APPLIED_WITH_TOKEN"))
                .andExpect(jsonPath("$.token").value("TKN-1"))
                .andExpect(jsonPath("$.caseEligible").value(false))
                .andExpect(jsonPath("$.investigationId").exists());
    }

    @Test
    void notFound_suggestsMissingPaymentCase() throws Exception {
        when(provider.lookup("ACC-1001", "PAY-NONE-1"))
                .thenReturn(new ProviderPayment(ProviderStatus.NOT_FOUND, null));

        investigate(TOKEN_A, body("ACC-1001", "PAY-NONE-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("NOT_FOUND"))
                .andExpect(jsonPath("$.suggestedCaseType").value("MISSING_PAYMENT"));
    }

    @Test
    void providerDown_advisesRetry_notMissing() throws Exception {
        when(provider.lookup("ACC-1001", "PAY-DOWN-1"))
                .thenThrow(new ProviderUnavailableException("down"));

        investigate(TOKEN_A, body("ACC-1001", "PAY-DOWN-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("PROVIDER_UNAVAILABLE"))
                .andExpect(jsonPath("$.caseEligible").value(false))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void tenantA_cannotInvestigateTenantBsAccount_andProviderIsNeverCalled() throws Exception {
        investigate(TOKEN_A, body("ACC-2001", "PAY-OK-1")).andExpect(status().isNotFound());
        verifyNoInteractions(provider);
    }

    @Test
    void tenantB_canInvestigateItsOwnAccount() throws Exception {
        when(provider.lookup("ACC-2001", "PAY-OK-1"))
                .thenReturn(new ProviderPayment(ProviderStatus.PENDING, null));

        investigate(TOKEN_B, body("ACC-2001", "PAY-OK-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("PENDING"));
    }

    @Test
    void invalidBody_isBadRequest() throws Exception {
        investigate(TOKEN_A, body("ACC-1001", "")).andExpect(status().isBadRequest());
        investigate(TOKEN_A, "{not json").andExpect(status().isBadRequest());
    }

    @Test
    void missingToken_isUnauthorized() throws Exception {
        investigate(null, body("ACC-1001", "PAY-OK-1")).andExpect(status().isUnauthorized());
    }
}