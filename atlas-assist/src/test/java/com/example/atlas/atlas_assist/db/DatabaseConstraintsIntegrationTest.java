package com.example.atlas.atlas_assist.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.atlas.atlas_assist.AbstractIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

class DatabaseConstraintsIntegrationTest extends AbstractIntegrationTest {

    private static final String INSERT_CASE = """
            insert into support_cases (id, tenant_id, investigation_id, account_id, payment_reference,
                case_type, status, idempotency_key, request_hash, notification_status)
            values (?, ?, ?, ?, 'PAY-DB-1', 'MISSING_PAYMENT', 'OPEN', ?, 'hash', 'PENDING')
            """;

    @Autowired
    JdbcTemplate jdbc;

    private UUID tenantAAccountId() {
        return jdbc.queryForObject(
                "select id from accounts where tenant_id = 'tenant-a' and account_number = 'ACC-1001'",
                UUID.class);
    }

    private UUID insertEligibleInvestigationForTenantA() {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into payment_investigations (id, tenant_id, account_id, payment_reference,
                    outcome, case_eligible, suggested_case_type, advice)
                values (?, 'tenant-a', ?, 'PAY-DB-1', 'NOT_FOUND', true, 'MISSING_PAYMENT', 'advice')
                """, id, tenantAAccountId());
        return id;
    }

    @Test
    void aCaseCanReferenceAnInvestigationOfTheSameTenant() {
        UUID investigationId = insertEligibleInvestigationForTenantA();

        int rows = jdbc.update(INSERT_CASE, UUID.randomUUID(), "tenant-a", investigationId,
                tenantAAccountId(), "db-key-" + UUID.randomUUID());

        assertThat(rows).isEqualTo(1);
    }

    @Test
    void aCaseCannotReferenceAnotherTenantsInvestigation() {
        UUID investigationId = insertEligibleInvestigationForTenantA();

        assertThatThrownBy(() -> jdbc.update(INSERT_CASE, UUID.randomUUID(), "tenant-b", investigationId,
                tenantAAccountId(), "db-key-" + UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void anEligibleInvestigationMustCarryACaseType() {
        assertThatThrownBy(() -> jdbc.update("""
                insert into payment_investigations (id, tenant_id, account_id, payment_reference,
                    outcome, case_eligible, suggested_case_type, advice)
                values (?, 'tenant-a', ?, 'PAY-DB-2', 'NOT_FOUND', true, null, 'advice')
                """, UUID.randomUUID(), tenantAAccountId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void accountNumbersAreUniquePerTenant() {
        assertThatThrownBy(() -> jdbc.update("""
                insert into accounts (id, tenant_id, account_number, holder_name, status)
                values (?, 'tenant-a', 'ACC-1001', 'Duplicate', 'ACTIVE')
                """, UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
