CREATE TABLE work_sample_assignments (
                                         id BIGSERIAL PRIMARY KEY,
                                         application_id BIGINT NOT NULL UNIQUE REFERENCES applications(id) ON DELETE CASCADE,
                                         job_id BIGINT NOT NULL,
                                         company_id BIGINT NOT NULL,
                                         candidate_user_id BIGINT NOT NULL,
                                         recruiter_user_id BIGINT NOT NULL,
                                         title VARCHAR(160) NOT NULL,
                                         brief TEXT NOT NULL,
                                         tech_stack VARCHAR(240),
                                         starter_repo_url VARCHAR(500),
                                         due_at TIMESTAMPTZ NOT NULL,
                                         status VARCHAR(20) NOT NULL DEFAULT 'ASSIGNED',
                                         repo_url VARCHAR(500),
                                         live_demo_url VARCHAR(500),
                                         submission_notes TEXT,
                                         submitted_at TIMESTAMPTZ,
                                         code_quality_score INT,
                                         architecture_score INT,
                                         correctness_score INT,
                                         documentation_score INT,
                                         overall_score_pct INT,
                                         reviewer_feedback TEXT,
                                         evaluated_at TIMESTAMPTZ,
                                         created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_work_sample_candidate ON work_sample_assignments(candidate_user_id);
CREATE INDEX idx_work_sample_company ON work_sample_assignments(company_id);