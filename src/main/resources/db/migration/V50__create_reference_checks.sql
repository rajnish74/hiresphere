CREATE TABLE IF NOT EXISTS reference_checks (
                                                id                   BIGSERIAL PRIMARY KEY,
                                                application_id       BIGINT NOT NULL REFERENCES applications(id) ON DELETE CASCADE,
    company_id           BIGINT NOT NULL,
    recruiter_user_id    BIGINT NOT NULL,
    candidate_name       VARCHAR(120) NOT NULL,
    job_title            VARCHAR(150) NOT NULL,
    company_name         VARCHAR(150) NOT NULL,
    referee_name         VARCHAR(120) NOT NULL,
    referee_email        VARCHAR(180) NOT NULL,
    relationship         VARCHAR(80) NOT NULL,
    token                VARCHAR(64) NOT NULL UNIQUE,
    status               VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    expires_at           TIMESTAMPTZ NOT NULL,
    technical_rating     INTEGER,
    teamwork_rating      INTEGER,
    ownership_rating     INTEGER,
    communication_rating INTEGER,
    overall_rating       DOUBLE PRECISION,
    would_rehire         BOOLEAN,
    strengths            TEXT,
    growth_areas         TEXT,
    submitted_at         TIMESTAMPTZ,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );

CREATE INDEX IF NOT EXISTS idx_reference_checks_app
    ON reference_checks(application_id, company_id);