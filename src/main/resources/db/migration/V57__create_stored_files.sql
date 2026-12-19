CREATE TABLE IF NOT EXISTS stored_files (
                                            storage_key VARCHAR(120) PRIMARY KEY,
    data BYTEA NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );