CREATE TABLE accounts (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      VARCHAR(50)  NOT NULL,
    account_number VARCHAR(32)  NOT NULL,
    holder_name    VARCHAR(120) NOT NULL,
    status         VARCHAR(20)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_accounts_tenant_number UNIQUE (tenant_id, account_number),
    CONSTRAINT ck_accounts_status CHECK (status IN ('ACTIVE', 'CLOSED'))
);