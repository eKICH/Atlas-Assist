package com.example.atlas.atlas_assist.account;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.atlas.atlas_assist.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

public class AccountApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Test
    void tenantA_readsItsOwnAccount() throws Exception {
        mvc.perform(get("/api/accounts/ACC-1001").header(HttpHeaders.AUTHORIZATION, TOKEN_A))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value("ACC-1001"))
                .andExpect(jsonPath("$.holderName").value("Alice Wanjiru"));
    }

    @Test
    void sameAccountNumber_returnsEachTenantsOwnData() throws Exception {
        mvc.perform(get("/api/accounts/ACC-1001").header(HttpHeaders.AUTHORIZATION, TOKEN_B))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.holderName").value("Brian Otieno"));
    }

    @Test
    void tenantA_cannotSeeTenantBOnlyAccount() throws Exception {
        mvc.perform(get("/api/accounts/ACC-2001").header(HttpHeaders.AUTHORIZATION, TOKEN_A))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Account not found"));
    }

    @Test
    void tenantB_cannotSeeTenantAOnlyAccount() throws Exception {
        mvc.perform(get("/api/accounts/ACC-1002").header(HttpHeaders.AUTHORIZATION, TOKEN_B))
                .andExpect(status().isNotFound());
    }

    @Test
    void unknownAccount_isNotFound() throws Exception {
        mvc.perform(get("/api/accounts/ACC-9999").header(HttpHeaders.AUTHORIZATION, TOKEN_A))
                .andExpect(status().isNotFound());
    }

    @Test
    void malformedAccountNumber_isBadRequest() throws Exception {
        mvc.perform(get("/api/accounts/a!").header(HttpHeaders.AUTHORIZATION, TOKEN_A))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingToken_isUnauthorized() throws Exception {
        mvc.perform(get("/api/accounts/ACC-1001")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongAuthScheme_isUnauthorized() throws Exception {
        mvc.perform(get("/api/accounts/ACC-1001").header(HttpHeaders.AUTHORIZATION, "Basic abc"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownToken_isUnauthorized() throws Exception {
        mvc.perform(get("/api/accounts/ACC-1001").header(HttpHeaders.AUTHORIZATION, "Bearer nope"))
                .andExpect(status().isUnauthorized());
    }

}
