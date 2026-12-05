CREATE TABLE user_oauth_accounts (
                                     id BIGSERIAL PRIMARY KEY,
                                     user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                     provider VARCHAR(20) NOT NULL,
                                     provider_user_id VARCHAR(120) NOT NULL,
                                     provider_email VARCHAR(150),
                                     provider_username VARCHAR(100),
                                     avatar_url VARCHAR(500),
                                     created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                     CONSTRAINT uq_oauth_provider_user UNIQUE (provider, provider_user_id)
);

CREATE INDEX idx_user_oauth_user_id ON user_oauth_accounts(user_id);