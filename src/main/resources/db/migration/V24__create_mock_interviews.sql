CREATE TABLE mock_interviews (
                                 id                  BIGSERIAL PRIMARY KEY,
                                 candidate_user_id   BIGINT       NOT NULL,
                                 job_id              BIGINT,
                                 role_title          VARCHAR(150) NOT NULL,
                                 difficulty          VARCHAR(20)  NOT NULL,
                                 status              VARCHAR(20)  NOT NULL,
                                 overall_score       INT,
                                 technical_score     INT,
                                 clarity_score       INT,
                                 communication_score INT,
                                 final_summary       TEXT,
                                 created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
                                 completed_at        TIMESTAMPTZ
);

CREATE INDEX idx_mock_interviews_candidate ON mock_interviews (candidate_user_id, created_at DESC);

CREATE TABLE mock_interview_turns (
                                      id                BIGSERIAL PRIMARY KEY,
                                      session_id        BIGINT       NOT NULL REFERENCES mock_interviews(id) ON DELETE CASCADE,
                                      turn_number       INT          NOT NULL,
                                      topic             VARCHAR(80)  NOT NULL,
                                      question          TEXT         NOT NULL,
                                      candidate_answer  TEXT,
                                      score             INT,
                                      feedback          TEXT,
                                      ideal_answer_hint TEXT,
                                      answered_at       TIMESTAMPTZ
);

CREATE INDEX idx_mock_turns_session ON mock_interview_turns (session_id, turn_number ASC);