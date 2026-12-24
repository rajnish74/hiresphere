CREATE TABLE IF NOT EXISTS company_api_keys (
                                                id            BIGSERIAL PRIMARY KEY,
                                                company_id    BIGINT       NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    created_by    BIGINT       NOT NULL REFERENCES users(id),
    name          VARCHAR(80)  NOT NULL,
    key_prefix    VARCHAR(24)  NOT NULL,
    key_hash      VARCHAR(64)  NOT NULL UNIQUE,
    scopes        VARCHAR(120) NOT NULL DEFAULT 'JOBS_READ',
    request_count BIGINT       NOT NULL DEFAULT 0,
    last_used_at  TIMESTAMPTZ,
    revoked_at    TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
    );

CREATE INDEX IF NOT EXISTS idx_api_keys_company
    ON company_api_keys (company_id, created_at DESC);
