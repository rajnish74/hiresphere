CREATE TABLE IF NOT EXISTS support_tickets (
    id                BIGSERIAL PRIMARY KEY,
    ticket_code       VARCHAR(24)  NOT NULL UNIQUE,
    user_id           BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_role         VARCHAR(20)  NOT NULL,
    user_email        VARCHAR(160) NOT NULL,
    user_name         VARCHAR(120) NOT NULL,
    category          VARCHAR(40)  NOT NULL,
    priority          VARCHAR(20)  NOT NULL DEFAULT 'NORMAL',
    subject           VARCHAR(200) NOT NULL,
    description       TEXT         NOT NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    admin_reply       TEXT,
    resolved_by_email VARCHAR(160),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    resolved_at       TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_support_tickets_user ON support_tickets(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_support_tickets_status ON support_tickets(status, created_at DESC);
