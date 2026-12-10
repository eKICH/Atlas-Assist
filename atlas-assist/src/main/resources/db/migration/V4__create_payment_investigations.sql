CREATE TABLE payment_investigations (
    id                  UUID         PRIMARY KEY,
    tenant_id           VARCHAR(50)  NOT NULL,
    account_id          UUID         NOT NULL REFERENCES accounts (id),
    payment_reference   VARCHAR(64)  NOT NULL,
    outcome             VARCHAR(30)  NOT NULL,
    case_eligible       BOOLEAN      NOT NULL,
    suggested_case_type VARCHAR(30),
    advice              VARCHAR(255) NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_investigations_outcome CHECK (outcome IN
        ('APPLIED_WITH_TOKEN', 'APPLIED_NO_TOKEN', 'PENDING',
         'REVERSED', 'NOT_FOUND', 'PROVIDER_UNAVAILABLE')),
    CONSTRAINT ck_investigations_case_type CHECK (suggested_case_type IS NULL
        OR suggested_case_type IN ('REVIEW', 'MISSING_PAYMENT')),
    CONSTRAINT ck_investigations_eligibility CHECK (
        (case_eligible AND suggested_case_type IS NOT NULL)
        OR (NOT case_eligible AND suggested_case_type IS NULL)),
    CONSTRAINT uq_investigations_id_tenant UNIQUE (id, tenant_id)
);

CREATE INDEX idx_investigations_tenant_created
    ON payment_investigations (tenant_id, created_at DESC);