CREATE TABLE skill_assessments (
                                   id                 BIGSERIAL PRIMARY KEY,
                                   candidate_user_id  BIGINT      NOT NULL,
                                   skill_topic        VARCHAR(80) NOT NULL,
                                   difficulty         VARCHAR(20) NOT NULL,
                                   total_questions    INT         NOT NULL,
                                   correct_count      INT,
                                   score_pct          INT,
                                   passed             BOOLEAN     NOT NULL DEFAULT FALSE,
                                   time_limit_seconds INT         NOT NULL,
                                   status             VARCHAR(20) NOT NULL,
                                   started_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                   completed_at       TIMESTAMPTZ
);

CREATE INDEX idx_skill_assessments_candidate ON skill_assessments (candidate_user_id, started_at DESC);

CREATE TABLE skill_assessment_questions (
                                            id              BIGSERIAL PRIMARY KEY,
                                            assessment_id   BIGINT      NOT NULL REFERENCES skill_assessments(id) ON DELETE CASCADE,
                                            question_index  INT         NOT NULL,
                                            question_text   TEXT        NOT NULL,
                                            option_a        TEXT        NOT NULL,
                                            option_b        TEXT        NOT NULL,
                                            option_c        TEXT        NOT NULL,
                                            option_d        TEXT        NOT NULL,
                                            correct_option  VARCHAR(1)  NOT NULL,
                                            selected_option VARCHAR(1),
                                            explanation     TEXT
);

CREATE INDEX idx_skill_assessment_q_parent ON skill_assessment_questions (assessment_id, question_index ASC);