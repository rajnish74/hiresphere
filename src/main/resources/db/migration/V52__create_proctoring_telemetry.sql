CREATE TABLE proctoring_events (
                                   id BIGSERIAL PRIMARY KEY,
                                   assignment_id BIGINT NOT NULL REFERENCES screening_assignments(id) ON DELETE CASCADE,
                                   candidate_user_id BIGINT NOT NULL,
                                   event_type VARCHAR(32) NOT NULL,
                                   severity VARCHAR(16) NOT NULL,
                                   detail VARCHAR(400),
                                   occurred_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE proctoring_reports (
                                    id BIGSERIAL PRIMARY KEY,
                                    assignment_id BIGINT NOT NULL UNIQUE REFERENCES screening_assignments(id) ON DELETE CASCADE,
                                    test_id BIGINT NOT NULL,
                                    integrity_score INT NOT NULL DEFAULT 100,
                                    risk_level VARCHAR(16) NOT NULL DEFAULT 'CLEAN',
                                    tab_switch_count INT NOT NULL DEFAULT 0,
                                    paste_burst_count INT NOT NULL DEFAULT 0,
                                    copy_attempt_count INT NOT NULL DEFAULT 0,
                                    fullscreen_exit_count INT NOT NULL DEFAULT 0,
                                    devtools_count INT NOT NULL DEFAULT 0,
                                    plagiarism_similarity_pct INT NOT NULL DEFAULT 0,
                                    plagiarism_matched_assignment_id BIGINT,
                                    submission_fingerprint TEXT,
                                    summary VARCHAR(500),
                                    computed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_proctoring_events_assignment ON proctoring_events(assignment_id, occurred_at DESC);
CREATE INDEX idx_proctoring_reports_test ON proctoring_reports(test_id);