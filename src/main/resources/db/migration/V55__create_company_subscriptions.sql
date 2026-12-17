CREATE TABLE company_subscriptions (
                                       id BIGSERIAL PRIMARY KEY,
                                       company_id BIGINT NOT NULL UNIQUE REFERENCES companies(id) ON DELETE CASCADE,
                                       plan_code VARCHAR(24) NOT NULL DEFAULT 'FREE',
                                       status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
                                       billing_cycle VARCHAR(16) NOT NULL DEFAULT 'MONTHLY',
                                       price_inr INT NOT NULL DEFAULT 0,
                                       max_active_jobs INT NOT NULL DEFAULT 3,
                                       max_team_seats INT NOT NULL DEFAULT 2,
                                       max_monthly_ai_credits INT NOT NULL DEFAULT 100,
                                       test_mode BOOLEAN NOT NULL DEFAULT TRUE,
                                       started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                       renews_at TIMESTAMPTZ,
                                       updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE subscription_events (
                                     id BIGSERIAL PRIMARY KEY,
                                     company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
                                     from_plan VARCHAR(24),
                                     to_plan VARCHAR(24) NOT NULL,
                                     billing_cycle VARCHAR(16) NOT NULL,
                                     amount_inr INT NOT NULL DEFAULT 0,
                                     note VARCHAR(240),
                                     actor_user_id BIGINT,
                                     created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_subscription_events_company ON subscription_events(company_id, created_at DESC);