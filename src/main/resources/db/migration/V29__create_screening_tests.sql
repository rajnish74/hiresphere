CREATE TABLE job_screening_tests (
                                     id                 BIGSERIAL PRIMARY KEY,
                                     job_id             BIGINT       NOT NULL UNIQUE REFERENCES jobs(id) ON DELETE CASCADE,
                                     recruiter_user_id  BIGINT       NOT NULL,
                                     title              VARCHAR(120) NOT NULL,
                                     pass_cutoff_pct    INT          NOT NULL DEFAULT 70,
                                     time_limit_minutes INT          NOT NULL DEFAULT 10,
                                     auto_shortlist     BOOLEAN      NOT NULL DEFAULT FALSE,
                                     created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE job_screening_questions (
                                         id             BIGSERIAL PRIMARY KEY,
                                         test_id        BIGINT     NOT NULL REFERENCES job_screening_tests(id) ON DELETE CASCADE,
                                         question_index INT        NOT NULL,
                                         question_text  TEXT       NOT NULL,
                                         option_a       TEXT       NOT NULL,
                                         option_b       TEXT       NOT NULL,
                                         option_c       TEXT       NOT NULL,
                                         option_d       TEXT       NOT NULL,
                                         correct_option VARCHAR(1) NOT NULL
);

CREATE INDEX idx_job_screening_q_test ON job_screening_questions (test_id, question_index ASC);

CREATE TABLE screening_assignments (
                                       id                BIGSERIAL PRIMARY KEY,
                                       test_id           BIGINT      NOT NULL REFERENCES job_screening_tests(id) ON DELETE CASCADE,
                                       application_id    BIGINT      NOT NULL UNIQUE REFERENCES applications(id) ON DELETE CASCADE,
                                       candidate_user_id BIGINT      NOT NULL,
                                       recruiter_user_id BIGINT      NOT NULL,
                                       status            VARCHAR(20) NOT NULL,
                                       score_pct         INT,
                                       correct_count     INT,
                                       total_questions   INT,
                                       passed            BOOLEAN     NOT NULL DEFAULT FALSE,
                                       tab_switch_count  INT         NOT NULL DEFAULT 0,
                                       assigned_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                       completed_at      TIMESTAMPTZ
);

CREATE INDEX idx_screening_assign_app ON screening_assignments (application_id);