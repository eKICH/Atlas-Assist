package com.example.atlas.atlas_assist.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(WhoAmIController.class)
@EnableConfigurationProperties(SecurityProperties.class)
public class TokenAuthFilterTest {

    @Autowired
    MockMvc mvc;

    @Test
    void missingToken_isRejected() throws Exception {
        mvc.perform(get("/api/whoami")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongScheme_isRejected() throws Exception {
        mvc.perform(get("/api/whoami").header("Authorization", "Basic abc"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownToken_isRejected() throws Exception {
        mvc.perform(get("/api/whoami").header("Authorization", "Bearer nope"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tenantAToken_resolvesTenantA() throws Exception {
        mvc.perform(get("/api/whoami").header("Authorization", "Bearer demo-token-tenant-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenantId").value("tenant-a"));
    }

    @Test
    void tenantBToken_resolvesTenantB() throws Exception {
        mvc.perform(get("/api/whoami").header("Authorization", "Bearer demo-token-tenant-b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenantId").value("tenant-b"));
    }

}
