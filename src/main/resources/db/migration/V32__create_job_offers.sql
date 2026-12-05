CREATE TABLE job_offers (
                            id BIGSERIAL PRIMARY KEY,
                            application_id BIGINT NOT NULL UNIQUE REFERENCES applications(id) ON DELETE CASCADE,
                            company_id BIGINT NOT NULL,
                            candidate_user_id BIGINT NOT NULL,
                            job_title VARCHAR(150) NOT NULL,
                            company_name VARCHAR(150) NOT NULL,
                            candidate_name VARCHAR(120) NOT NULL,
                            offered_ctc VARCHAR(80) NOT NULL,
                            joining_date DATE NOT NULL,
                            work_location VARCHAR(120) NOT NULL,
                            employment_type VARCHAR(40) NOT NULL,
                            expires_at DATE NOT NULL,
                            terms_notes TEXT,
                            status VARCHAR(20) NOT NULL,
                            signed_name VARCHAR(120),
                            responded_at TIMESTAMPTZ,
                            decline_reason VARCHAR(500),
                            created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                            updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_job_offers_company_id ON job_offers(company_id);
CREATE INDEX idx_job_offers_candidate_id ON job_offers(candidate_user_id);