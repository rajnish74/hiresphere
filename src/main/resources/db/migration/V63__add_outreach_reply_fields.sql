ALTER TABLE outreach_enrollments
    ADD COLUMN IF NOT EXISTS reply_token   VARCHAR(64),
    ADD COLUMN IF NOT EXISTS reply_message TEXT,
    ADD COLUMN IF NOT EXISTS replied_at    TIMESTAMPTZ;

UPDATE outreach_enrollments
SET reply_token = md5(random()::text || id::text || clock_timestamp()::text)
WHERE reply_token IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS idx_outreach_enrollments_reply_token
    ON outreach_enrollments (reply_token);
