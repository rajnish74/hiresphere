CREATE TABLE webhook_endpoints (
                                   id              BIGSERIAL    PRIMARY KEY,
                                   company_id      BIGINT       NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
                                   url             VARCHAR(500) NOT NULL,
                                   description     VARCHAR(200),
                                   signing_secret  VARCHAR(80)  NOT NULL,
                                   events          TEXT         NOT NULL,
                                   active          BOOLEAN      NOT NULL DEFAULT TRUE,
                                   created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
                                   updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_webhook_endpoints_company ON webhook_endpoints (company_id);

CREATE TABLE webhook_deliveries (
                                    id              BIGSERIAL    PRIMARY KEY,
                                    endpoint_id     BIGINT       NOT NULL REFERENCES webhook_endpoints(id) ON DELETE CASCADE,
                                    company_id      BIGINT       NOT NULL,
                                    event_type      VARCHAR(50)  NOT NULL,
                                    payload         TEXT         NOT NULL,
                                    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
                                    http_status     INT,
                                    response_body   TEXT,
                                    error_message   VARCHAR(300),
                                    attempt_count   INT          NOT NULL DEFAULT 0,
                                    next_retry_at   TIMESTAMPTZ,
                                    delivered_at    TIMESTAMPTZ,
                                    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_webhook_deliveries_endpoint ON webhook_deliveries (endpoint_id, created_at DESC);

CREATE INDEX idx_webhook_deliveries_retry
    ON webhook_deliveries (next_retry_at)
    WHERE status = 'RETRYING';