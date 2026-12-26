CREATE TABLE IF NOT EXISTS system_error_logs (
                                                 id              BIGSERIAL PRIMARY KEY,
                                                 request_id      VARCHAR(64),
    http_method     VARCHAR(12)  NOT NULL,
    path            VARCHAR(255) NOT NULL,
    exception_class VARCHAR(160) NOT NULL,
    message         VARCHAR(500),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
    );

CREATE INDEX IF NOT EXISTS idx_system_errors_created
    ON system_error_logs (created_at DESC);
