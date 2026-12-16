CREATE TABLE behavioral_assessments (
                                        id BIGSERIAL PRIMARY KEY,
                                        application_id BIGINT NOT NULL UNIQUE REFERENCES applications(id) ON DELETE CASCADE,
                                        job_id BIGINT NOT NULL,
                                        company_id BIGINT NOT NULL,
                                        candidate_user_id BIGINT NOT NULL,
                                        recruiter_user_id BIGINT NOT NULL,
                                        status VARCHAR(20) NOT NULL DEFAULT 'ASSIGNED',
                                        answers_json TEXT,
                                        ownership_score INT,
                                        collaboration_score INT,
                                        adaptability_score INT,
                                        communication_score INT,
                                        execution_score INT,
                                        overall_fit_score INT,
                                        archetype VARCHAR(80),
                                        summary VARCHAR(500),
                                        probe_questions TEXT,
                                        assigned_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                        completed_at TIMESTAMPTZ
);

CREATE INDEX idx_behavioral_candidate ON behavioral_assessments(candidate_user_id);
CREATE INDEX idx_behavioral_company ON behavioral_assessments(company_id);