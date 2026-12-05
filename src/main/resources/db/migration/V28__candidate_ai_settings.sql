CREATE TABLE candidate_ai_settings (
                                       user_id         BIGINT      PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
                                       allow_ai_review BOOLEAN     NOT NULL DEFAULT FALSE,
                                       updated_at      TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);