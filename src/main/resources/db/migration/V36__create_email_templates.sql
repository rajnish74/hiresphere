CREATE TABLE company_email_templates (
                                         id BIGSERIAL PRIMARY KEY,
                                         company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
                                         name VARCHAR(100) NOT NULL,
                                         subject VARCHAR(200) NOT NULL,
                                         body TEXT NOT NULL,
                                         category VARCHAR(40) NOT NULL DEFAULT 'GENERAL',
                                         created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                         updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_company_email_templates_company ON company_email_templates(company_id);