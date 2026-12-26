CREATE TABLE IF NOT EXISTS rag_documents (
                                             id              BIGSERIAL PRIMARY KEY,
                                             company_id      BIGINT       NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    entity_type     VARCHAR(24)  NOT NULL,
    entity_id       BIGINT       NOT NULL,
    job_id          BIGINT,
    title           VARCHAR(200) NOT NULL,
    subtitle        VARCHAR(200),
    content_text    TEXT         NOT NULL,
    embedding_json  TEXT         NOT NULL,
    embedding_model VARCHAR(64)  NOT NULL DEFAULT 'text-embedding-004',
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (company_id, entity_type, entity_id)
    );

CREATE INDEX IF NOT EXISTS idx_rag_docs_company_type
    ON rag_documents (company_id, entity_type);
