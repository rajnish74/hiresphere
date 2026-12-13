CREATE TABLE onboarding_plans (
                                  id                 BIGSERIAL PRIMARY KEY,
                                  application_id     BIGINT NOT NULL UNIQUE REFERENCES applications(id) ON DELETE CASCADE,
                                  company_id         BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
                                  candidate_user_id  BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                  candidate_name     VARCHAR(160) NOT NULL,
                                  job_title          VARCHAR(200) NOT NULL,
                                  company_name       VARCHAR(200) NOT NULL,
                                  status             VARCHAR(24) NOT NULL DEFAULT 'IN_PROGRESS',
                                  start_date         DATE,
                                  welcome_note       TEXT,
                                  created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                  updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_onboarding_plans_company ON onboarding_plans (company_id, created_at DESC);
CREATE INDEX idx_onboarding_plans_candidate ON onboarding_plans (candidate_user_id, created_at DESC);

CREATE TABLE onboarding_tasks (
                                  id                    BIGSERIAL PRIMARY KEY,
                                  plan_id               BIGINT NOT NULL REFERENCES onboarding_plans(id) ON DELETE CASCADE,
                                  title                 VARCHAR(200) NOT NULL,
                                  description           TEXT,
                                  category              VARCHAR(32) NOT NULL DEFAULT 'DOCUMENTS',
                                  owner_type            VARCHAR(20) NOT NULL DEFAULT 'CANDIDATE',
                                  due_date              DATE,
                                  sort_order            INT NOT NULL DEFAULT 0,
                                  completed             BOOLEAN NOT NULL DEFAULT FALSE,
                                  completed_at          TIMESTAMPTZ,
                                  completed_by_user_id  BIGINT REFERENCES users(id) ON DELETE SET NULL,
                                  completion_note       VARCHAR(500),
                                  created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_onboarding_tasks_plan ON onboarding_tasks (plan_id, sort_order ASC, id ASC);