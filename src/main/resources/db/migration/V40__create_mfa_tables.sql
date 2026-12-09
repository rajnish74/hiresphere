CREATE TABLE user_mfa (
                          user_id            BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
                          encrypted_secret   TEXT        NOT NULL,
                          enabled            BOOLEAN     NOT NULL DEFAULT FALSE,
                          last_used_step     BIGINT,
                          enabled_at         TIMESTAMPTZ,
                          created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                          updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE user_mfa_backup_codes (
                                       id                 BIGSERIAL   PRIMARY KEY,
                                       user_id            BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                       code_hash          VARCHAR(64) NOT NULL,
                                       used_at            TIMESTAMPTZ,
                                       created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_mfa_backup_codes_user_unused
    ON user_mfa_backup_codes (user_id)
    WHERE used_at IS NULL;