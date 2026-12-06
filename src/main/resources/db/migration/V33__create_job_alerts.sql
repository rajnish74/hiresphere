CREATE TABLE job_alerts (
                            id BIGSERIAL PRIMARY KEY,
                            candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                            alert_name VARCHAR(100) NOT NULL,
                            keywords VARCHAR(200),
                            location VARCHAR(100),
                            work_mode VARCHAR(20),
                            min_salary_annual NUMERIC(12, 2),
                            email_enabled BOOLEAN NOT NULL DEFAULT TRUE,
                            active BOOLEAN NOT NULL DEFAULT TRUE,
                            last_matched_at TIMESTAMPTZ,
                            match_count INT NOT NULL DEFAULT 0,
                            created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_job_alerts_candidate_id ON job_alerts(candidate_user_id);
CREATE INDEX idx_job_alerts_active ON job_alerts(active);