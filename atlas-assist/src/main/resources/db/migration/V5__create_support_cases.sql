CREATE TABLE support_cases (
    id                  UUID         PRIMARY KEY,
    tenant_id           VARCHAR(50)  NOT NULL,
    investigation_id    UUID         NOT NULL,
    account_id          UUID         NOT NULL REFERENCES accounts (id),
    payment_reference   VARCHAR(64)  NOT NULL,
    case_type           VARCHAR(30)  NOT NULL,
    note                VARCHAR(500),
    status              VARCHAR(20)  NOT NULL,
    idempotency_key     VARCHAR(64)  NOT NULL,
    request_hash        VARCHAR(64)  NOT NULL,
    notification_status VARCHAR(20)  NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_cases_investigation FOREIGN KEY (investigation_id, tenant_id)
        REFERENCES payment_investigations (id, tenant_id),
    CONSTRAINT uq_cases_tenant_key UNIQUE (tenant_id, idempotency_key),
    CONSTRAINT uq_cases_tenant_investigation UNIQUE (tenant_id, investigation_id),
    CONSTRAINT ck_cases_type CHECK (case_type IN ('REVIEW', 'MISSING_PAYMENT')),
    CONSTRAINT ck_cases_status CHECK (status IN ('OPEN')),
    CONSTRAINT ck_cases_notification CHECK (notification_status IN ('PENDING', 'SENT', 'FAILED'))
);

CREATE INDEX idx_cases_tenant_created ON support_cases (tenant_id, created_at DESC, id DESC);