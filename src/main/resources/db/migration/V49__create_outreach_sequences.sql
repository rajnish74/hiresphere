CREATE TABLE IF NOT EXISTS outreach_sequences (
                                                  id                BIGSERIAL PRIMARY KEY,
                                                  company_id        BIGINT NOT NULL,
                                                  recruiter_user_id BIGINT NOT NULL,
                                                  name              VARCHAR(150) NOT NULL,
    job_title         VARCHAR(150) NOT NULL,
    status            VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );

CREATE INDEX IF NOT EXISTS idx_outreach_sequences_recruiter
    ON outreach_sequences(recruiter_user_id);

CREATE TABLE IF NOT EXISTS outreach_sequence_steps (
                                                       id               BIGSERIAL PRIMARY KEY,
                                                       sequence_id      BIGINT NOT NULL REFERENCES outreach_sequences(id) ON DELETE CASCADE,
    step_order       INTEGER NOT NULL,
    delay_days       INTEGER NOT NULL DEFAULT 0,
    subject_template VARCHAR(250) NOT NULL,
    body_template    TEXT NOT NULL,
    UNIQUE (sequence_id, step_order)
    );

CREATE TABLE IF NOT EXISTS outreach_enrollments (
                                                    id                 BIGSERIAL PRIMARY KEY,
                                                    sequence_id        BIGINT NOT NULL REFERENCES outreach_sequences(id) ON DELETE CASCADE,
    recruiter_user_id  BIGINT NOT NULL,
    candidate_name     VARCHAR(120) NOT NULL,
    candidate_email    VARCHAR(180) NOT NULL,
    current_step_order INTEGER NOT NULL DEFAULT 0,
    status             VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    next_send_at       TIMESTAMPTZ,
    last_sent_at       TIMESTAMPTZ,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (sequence_id, candidate_email)
    );

CREATE INDEX IF NOT EXISTS idx_outreach_enrollments_due
    ON outreach_enrollments(status, next_send_at);

CREATE TABLE IF NOT EXISTS outreach_delivery_logs (
                                                      id              BIGSERIAL PRIMARY KEY,
                                                      enrollment_id   BIGINT NOT NULL REFERENCES outreach_enrollments(id) ON DELETE CASCADE,
    sequence_id     BIGINT NOT NULL,
    step_order      INTEGER NOT NULL,
    recipient_email VARCHAR(180) NOT NULL,
    subject         VARCHAR(250) NOT NULL,
    status          VARCHAR(20) NOT NULL,
    error_message   TEXT,
    sent_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );

CREATE INDEX IF NOT EXISTS idx_outreach_logs_sequence
    ON outreach_delivery_logs(sequence_id);