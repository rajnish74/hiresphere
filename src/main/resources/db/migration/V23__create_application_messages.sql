CREATE TABLE application_messages (
                                      id             BIGSERIAL PRIMARY KEY,
                                      application_id BIGINT       NOT NULL REFERENCES applications(id) ON DELETE CASCADE,
                                      sender_user_id BIGINT       NOT NULL,
                                      sender_role    VARCHAR(20)  NOT NULL,
                                      sender_name    VARCHAR(100) NOT NULL,
                                      body           TEXT         NOT NULL,
                                      read_at        TIMESTAMPTZ,
                                      created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_app_messages_application ON application_messages (application_id, created_at ASC);