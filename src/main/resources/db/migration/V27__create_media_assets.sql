CREATE TABLE media_assets (
                              owner_type   VARCHAR(20)  NOT NULL,
                              owner_id     BIGINT       NOT NULL,
                              storage_key  VARCHAR(120) NOT NULL,
                              content_type VARCHAR(60)  NOT NULL,
                              updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
                              PRIMARY KEY (owner_type, owner_id)
);