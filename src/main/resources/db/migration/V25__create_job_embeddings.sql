CREATE TABLE job_embeddings (
                                job_id       BIGINT      PRIMARY KEY REFERENCES jobs(id) ON DELETE CASCADE,
                                content_hash VARCHAR(64) NOT NULL,
                                model_name   VARCHAR(64) NOT NULL,
                                vector_csv   TEXT        NOT NULL,
                                updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);