CREATE TABLE interview_scorecards (
                                      id BIGSERIAL PRIMARY KEY,
                                      application_id BIGINT NOT NULL REFERENCES applications(id) ON DELETE CASCADE,
                                      company_id BIGINT NOT NULL,
                                      reviewer_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                      reviewer_name VARCHAR(120) NOT NULL,
                                      round_name VARCHAR(80) NOT NULL,
                                      technical_rating SMALLINT NOT NULL CHECK (technical_rating BETWEEN 1 AND 5),
                                      problem_solving_rating SMALLINT NOT NULL CHECK (problem_solving_rating BETWEEN 1 AND 5),
                                      communication_rating SMALLINT NOT NULL CHECK (communication_rating BETWEEN 1 AND 5),
                                      culture_fit_rating SMALLINT NOT NULL CHECK (culture_fit_rating BETWEEN 1 AND 5),
                                      overall_score DOUBLE PRECISION NOT NULL,
                                      recommendation VARCHAR(20) NOT NULL,
                                      strengths TEXT,
                                      concerns TEXT,
                                      summary TEXT,
                                      created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                      updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_scorecards_application_id ON interview_scorecards(application_id);
CREATE INDEX idx_scorecards_company_id ON interview_scorecards(company_id);