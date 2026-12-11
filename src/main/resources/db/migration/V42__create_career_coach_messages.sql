CREATE TABLE career_coach_messages (
                                       id         BIGSERIAL PRIMARY KEY,
                                       user_id    BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                       role       VARCHAR(16) NOT NULL CHECK (role IN ('USER', 'ASSISTANT')),
                                       content    TEXT        NOT NULL,
                                       created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_career_coach_user_created
    ON career_coach_messages (user_id, created_at DESC);