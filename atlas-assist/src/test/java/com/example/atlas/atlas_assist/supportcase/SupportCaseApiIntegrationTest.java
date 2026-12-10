package com.example.atlas.atlas_assist.supportcase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.atlas.atlas_assist.AbstractIntegrationTest;
import com.example.atlas.atlas_assist.integration.NotificationException;
import com.example.atlas.atlas_assist.integration.Notifier;
import com.example.atlas.atlas_assist.integration.PaymentProvider;
import com.example.atlas.atlas_assist.integration.ProviderPayment;
import com.example.atlas.atlas_assist.integration.ProviderStatus;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class SupportCaseApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @MockitoBean
    PaymentProvider provider;
    @MockitoBean
    Notifier notifier;

    // ---- helpers (names deliberately differ from the static imports: get, post,
    // status) ----

    private String newEligibleInvestigation(String token, String account, String reference) throws Exception {
        when(provider.lookup(account, reference))
                .thenReturn(new ProviderPayment(ProviderStatus.NOT_FOUND, null));
        return investigationId(token, account, reference);
    }

    private String newIneligibleInvestigation(String token, String account, String reference) throws Exception {
        when(provider.lookup(account, reference))
                .thenReturn(new ProviderPayment(ProviderStatus.PENDING, null));
        return investigationId(token, account, reference);
    }

    private String investigationId(String token, String account, String reference) throws Exception {
        String response = mvc.perform(post("/api/payment-investigations")
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"accountNumber\":\"%s\",\"paymentReference\":\"%s\"}"
                        .formatted(account, reference)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.investigationId");
    }

    private static String caseBody(String investigationId, String note) {
        return note == null
                ? "{\"investigationId\":\"%s\"}".formatted(investigationId)
                : "{\"investigationId\":\"%s\",\"note\":\"%s\"}".formatted(investigationId, note);
    }

    private ResultActions createCase(String token, String key, String json) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/support-cases")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, token);
        }
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        return mvc.perform(request);
    }

    private String newCase(String token, String account, String reference) throws Exception {
        String investigationId = newEligibleInvestigation(token, account, reference);
        String response = createCase(token, UUID.randomUUID().toString(), caseBody(investigationId, null))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.caseId");
    }

    private static String newKey() {
        return UUID.randomUUID().toString();
    }

    // ---- creating and reading ----

    @Test
    void createsACase_thenReadsItById() throws Exception {
        String investigationId = newEligibleInvestigation(TOKEN_A, "ACC-1001", "PAY-MISSING-1");

        String response = createCase(TOKEN_A, newKey(), caseBody(investigationId, "customer called"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.caseType").value("MISSING_PAYMENT"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.notificationStatus").value("SENT"))
                .andExpect(jsonPath("$.note").value("customer called"))
                .andReturn().getResponse().getContentAsString();
        String caseId = JsonPath.read(response, "$.caseId");

        mvc.perform(get("/api/support-cases/" + caseId).header(HttpHeaders.AUTHORIZATION, TOKEN_A))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.caseId").value(caseId))
                .andExpect(jsonPath("$.paymentReference").value("PAY-MISSING-1"));
    }

    // ---- idempotency ----

    @Test
    void retryWithSameKeyAndPayload_returnsTheSameCase_andNotifiesOnce() throws Exception {
        String investigationId = newEligibleInvestigation(TOKEN_A, "ACC-1001", "PAY-MISSING-2");
        String key = newKey();
        String json = caseBody(investigationId, "retry me");

        String first = createCase(TOKEN_A, key, json).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String second = createCase(TOKEN_A, key, json).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat((String) JsonPath.read(second, "$.caseId"))
                .isEqualTo(JsonPath.read(first, "$.caseId"));
        verify(notifier, times(1)).caseCreated(any());
    }

    @Test
    void sameKeyWithChangedPayload_isConflict() throws Exception {
        String investigationId = newEligibleInvestigation(TOKEN_A, "ACC-1001", "PAY-MISSING-3");
        String key = newKey();

        createCase(TOKEN_A, key, caseBody(investigationId, "original")).andExpect(status().isCreated());
        createCase(TOKEN_A, key, caseBody(investigationId, "changed")).andExpect(status().isConflict());
    }

    @Test
    void newKeyForAnInvestigationThatAlreadyHasACase_isConflict() throws Exception {
        String investigationId = newEligibleInvestigation(TOKEN_A, "ACC-1001", "PAY-MISSING-4");

        createCase(TOKEN_A, newKey(), caseBody(investigationId, null)).andExpect(status().isCreated());
        createCase(TOKEN_A, newKey(), caseBody(investigationId, null)).andExpect(status().isConflict());
    }

    @Test
    void sameKeyUsedByTwoTenants_createsTwoSeparateCases() throws Exception {
        String key = newKey();
        String investigationA = newEligibleInvestigation(TOKEN_A, "ACC-1001", "PAY-MISSING-5");
        String investigationB = newEligibleInvestigation(TOKEN_B, "ACC-2001", "PAY-MISSING-5");

        createCase(TOKEN_A, key, caseBody(investigationA, null)).andExpect(status().isCreated());
        createCase(TOKEN_B, key, caseBody(investigationB, null)).andExpect(status().isCreated());
    }

    @Test
    void concurrentRetriesWithTheSameKey_createExactlyOneCase() throws Exception {
        String investigationId = newEligibleInvestigation(TOKEN_A, "ACC-1001", "PAY-RACE-1");
        String key = newKey();
        String json = caseBody(investigationId, "race");
        int threads = 8;

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<MvcResult>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                return createCase(TOKEN_A, key, json).andReturn();
            }));
        }
        ready.await();
        go.countDown();

        Set<String> caseIds = new HashSet<>();
        int created = 0;
        for (Future<MvcResult> future : futures) {
            MvcResult result = future.get(30, TimeUnit.SECONDS);
            int code = result.getResponse().getStatus();
            assertThat(code).isIn(200, 201);
            if (code == 201) {
                created++;
            }
            caseIds.add(JsonPath.read(result.getResponse().getContentAsString(), "$.caseId"));
        }
        pool.shutdown();

        assertThat(created).isEqualTo(1);
        assertThat(caseIds).hasSize(1);
        Integer rows = jdbc.queryForObject(
                "select count(*) from support_cases where tenant_id = ? and idempotency_key = ?",
                Integer.class, "tenant-a", key);
        assertThat(rows).isEqualTo(1);
        verify(notifier, times(1)).caseCreated(any());
    }

    // ---- eligibility and validation ----

    @Test
    void ineligibleInvestigation_isUnprocessable() throws Exception {
        String investigationId = newIneligibleInvestigation(TOKEN_A, "ACC-1001", "PAY-PENDING-1");

        createCase(TOKEN_A, newKey(), caseBody(investigationId, null)).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unknownInvestigation_isNotFound() throws Exception {
        createCase(TOKEN_A, newKey(), caseBody(UUID.randomUUID().toString(), null))
                .andExpect(status().isNotFound());
    }

    @Test
    void missingIdempotencyKey_isBadRequest() throws Exception {
        createCase(TOKEN_A, null, caseBody(UUID.randomUUID().toString(), null))
                .andExpect(status().isBadRequest());
    }

    @Test
    void badIdempotencyKey_isBadRequest() throws Exception {
        createCase(TOKEN_A, "short", caseBody(UUID.randomUUID().toString(), null))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingToken_isUnauthorized() throws Exception {
        createCase(null, newKey(), caseBody(UUID.randomUUID().toString(), null))
                .andExpect(status().isUnauthorized());
    }

    // ---- tenant isolation ----

    @Test
    void tenantB_cannotCreateACaseFromTenantAsInvestigation() throws Exception {
        String investigationA = newEligibleInvestigation(TOKEN_A, "ACC-1001", "PAY-MISSING-6");

        createCase(TOKEN_B, newKey(), caseBody(investigationA, null)).andExpect(status().isNotFound());
    }

    @Test
    void tenantB_cannotReadTenantAsCase() throws Exception {
        String caseId = newCase(TOKEN_A, "ACC-1001", "PAY-MISSING-7");

        mvc.perform(get("/api/support-cases/" + caseId).header(HttpHeaders.AUTHORIZATION, TOKEN_B))
                .andExpect(status().isNotFound());
    }

    @Test
    void tenantB_listNeverContainsTenantAsCases() throws Exception {
        String caseId = newCase(TOKEN_A, "ACC-1001", "PAY-MISSING-8");

        mvc.perform(get("/api/support-cases?size=100").header(HttpHeaders.AUTHORIZATION, TOKEN_B))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].caseId", not(hasItem(caseId))));
    }

    // ---- notification failure ----

    @Test
    void notificationFailure_stillCreatesTheCase_andMarksItFailed() throws Exception {
        doThrow(new NotificationException("hook down")).when(notifier).caseCreated(any());
        String investigationId = newEligibleInvestigation(TOKEN_A, "ACC-1001", "PAY-NOTIFYFAIL-1");

        String response = createCase(TOKEN_A, newKey(), caseBody(investigationId, null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationStatus").value("FAILED"))
                .andReturn().getResponse().getContentAsString();
        String caseId = JsonPath.read(response, "$.caseId");

        mvc.perform(get("/api/support-cases/" + caseId).header(HttpHeaders.AUTHORIZATION, TOKEN_A))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationStatus").value("FAILED"));
    }

    // ---- reading and pagination ----

    @Test
    void unknownCaseId_isNotFound_andMalformedIdIsBadRequest() throws Exception {
        mvc.perform(get("/api/support-cases/" + UUID.randomUUID()).header(HttpHeaders.AUTHORIZATION, TOKEN_A))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/support-cases/not-a-uuid").header(HttpHeaders.AUTHORIZATION, TOKEN_A))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listIsPaginated() throws Exception {
        newCase(TOKEN_A, "ACC-1001", "PAY-PAGE-1");
        newCase(TOKEN_A, "ACC-1001", "PAY-PAGE-2");
        newCase(TOKEN_A, "ACC-1001", "PAY-PAGE-3");

        mvc.perform(get("/api/support-cases?page=0&size=2").header(HttpHeaders.AUTHORIZATION, TOKEN_A))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(3)));
    }

    @Test
    void badPaginationParameters_areBadRequests() throws Exception {
        mvc.perform(get("/api/support-cases?size=0").header(HttpHeaders.AUTHORIZATION, TOKEN_A))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/support-cases?size=1000").header(HttpHeaders.AUTHORIZATION, TOKEN_A))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/support-cases?page=-1").header(HttpHeaders.AUTHORIZATION, TOKEN_A))
                .andExpect(status().isBadRequest());
    }
}
