CREATE TABLE referrals (
                           id                 BIGSERIAL    PRIMARY KEY,
                           referrer_user_id   BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                           job_id             BIGINT       NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
                           candidate_name     VARCHAR(100) NOT NULL,
                           candidate_email    VARCHAR(150) NOT NULL,
                           note               VARCHAR(500),
                           referral_code      VARCHAR(24)  NOT NULL UNIQUE,
                           status             VARCHAR(20)  NOT NULL DEFAULT 'INVITED'
                               CHECK (status IN ('INVITED', 'CLAIMED', 'HIRED')),
                           claimed_by_user_id BIGINT       REFERENCES users(id) ON DELETE SET NULL,
                           created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
                           claimed_at         TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_referrals_referrer_job_email
    ON referrals (referrer_user_id, job_id, LOWER(candidate_email));

CREATE INDEX idx_referrals_referrer_created
    ON referrals (referrer_user_id, created_at DESC);