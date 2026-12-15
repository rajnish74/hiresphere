CREATE TABLE IF NOT EXISTS interview_transcript_summaries (
                                                              id                       BIGSERIAL PRIMARY KEY,
                                                              interview_id             BIGINT NOT NULL UNIQUE REFERENCES interviews(id) ON DELETE CASCADE,
    recruiter_user_id        BIGINT NOT NULL,
    raw_transcript           TEXT NOT NULL,
    executive_summary        TEXT NOT NULL,
    recommendation           VARCHAR(32) NOT NULL,
    overall_score            INTEGER NOT NULL,
    technical_score          INTEGER NOT NULL,
    communication_score      INTEGER NOT NULL,
    problem_solving_score    INTEGER NOT NULL,
    strengths_json           TEXT NOT NULL DEFAULT '[]',
    concerns_json            TEXT NOT NULL DEFAULT '[]',
    topics_json              TEXT NOT NULL DEFAULT '[]',
    follow_up_questions_json TEXT NOT NULL DEFAULT '[]',
    source                   VARCHAR(20) NOT NULL DEFAULT 'AI',
    created_at               TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at               TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );

CREATE INDEX IF NOT EXISTS idx_transcript_summaries_recruiter
    ON interview_transcript_summaries(recruiter_user_id);