CREATE TABLE interviews (
                            id                BIGSERIAL PRIMARY KEY,
                            application_id    BIGINT       NOT NULL REFERENCES applications(id) ON DELETE CASCADE,
                            recruiter_user_id BIGINT       NOT NULL,
                            candidate_user_id BIGINT       NOT NULL,
                            job_title         VARCHAR(150) NOT NULL,
                            candidate_name    VARCHAR(100) NOT NULL,
                            round_title       VARCHAR(120) NOT NULL,
                            meeting_link      VARCHAR(500),
                            notes             TEXT,
                            status            VARCHAR(20)  NOT NULL,
                            confirmed_slot_id BIGINT,
                            created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
                            updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
                            version           BIGINT       NOT NULL DEFAULT 0,
                            deleted           BOOLEAN      NOT NULL DEFAULT FALSE,
                            deleted_at        TIMESTAMPTZ
);

CREATE INDEX idx_interviews_application ON interviews (application_id) WHERE deleted = FALSE;
CREATE INDEX idx_interviews_recruiter   ON interviews (recruiter_user_id) WHERE deleted = FALSE;
CREATE INDEX idx_interviews_candidate   ON interviews (candidate_user_id) WHERE deleted = FALSE;

CREATE TABLE interview_slots (
                                 id           BIGSERIAL PRIMARY KEY,
                                 interview_id BIGINT      NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
                                 starts_at    TIMESTAMPTZ NOT NULL,
                                 ends_at      TIMESTAMPTZ NOT NULL,
                                 selected     BOOLEAN     NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_interview_slots_interview ON interview_slots (interview_id);