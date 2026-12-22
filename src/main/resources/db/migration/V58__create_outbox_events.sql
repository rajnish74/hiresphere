CREATE TABLE outbox_events (
                               id              BIGSERIAL PRIMARY KEY,
                               aggregate_type  VARCHAR(60)  NOT NULL,
                               aggregate_id    VARCHAR(64)  NOT NULL,
                               event_type      VARCHAR(80)  NOT NULL,
                               payload         TEXT         NOT NULL,
                               status          VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
                               retry_count     INT          NOT NULL DEFAULT 0,
                               max_retries     INT          NOT NULL DEFAULT 5,
                               next_attempt_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
                               last_error      TEXT,
                               created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
                               processed_at    TIMESTAMPTZ,
                               CONSTRAINT chk_outbox_status CHECK (status IN ('PENDING', 'PROCESSED', 'DEAD'))
);

-- Partial index keeps worker polling O(due events) even when millions of rows are PROCESSED
CREATE INDEX idx_outbox_pending_due
    ON outbox_events (next_attempt_at, id)
    WHERE status = 'PENDING';

CREATE INDEX idx_outbox_status_created
    ON outbox_events (status, created_at DESC);
