CREATE TABLE company_career_pages (
                                      id                BIGSERIAL PRIMARY KEY,
                                      company_id        BIGINT NOT NULL UNIQUE REFERENCES companies(id) ON DELETE CASCADE,
                                      slug              VARCHAR(90) NOT NULL UNIQUE,
                                      tagline           VARCHAR(220),
                                      accent_color      VARCHAR(24) NOT NULL DEFAULT 'indigo',
                                      culture_summary   TEXT,
                                      perks_json        TEXT NOT NULL DEFAULT '[]',
                                      tech_stack_json   TEXT NOT NULL DEFAULT '[]',
                                      hiring_steps_json TEXT NOT NULL DEFAULT '[]',
                                      published         BOOLEAN NOT NULL DEFAULT FALSE,
                                      created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                      updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_career_pages_slug ON company_career_pages (slug);

CREATE TABLE company_reviews (
                                 id                   BIGSERIAL PRIMARY KEY,
                                 company_id           BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
                                 author_user_id       BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                 author_display_name  VARCHAR(120) NOT NULL,
                                 anonymous            BOOLEAN NOT NULL DEFAULT FALSE,
                                 role_title           VARCHAR(120),
                                 reviewer_badge       VARCHAR(24) NOT NULL DEFAULT 'COMMUNITY',
                                 overall_rating       SMALLINT NOT NULL CHECK (overall_rating BETWEEN 1 AND 5),
                                 interview_rating     SMALLINT NOT NULL CHECK (interview_rating BETWEEN 1 AND 5),
                                 culture_rating       SMALLINT NOT NULL CHECK (culture_rating BETWEEN 1 AND 5),
                                 compensation_rating  SMALLINT NOT NULL CHECK (compensation_rating BETWEEN 1 AND 5),
                                 recommends_company   BOOLEAN NOT NULL DEFAULT TRUE,
                                 headline             VARCHAR(160) NOT NULL,
                                 pros                 TEXT NOT NULL,
                                 cons                 TEXT NOT NULL,
                                 recruiter_reply      TEXT,
                                 recruiter_replied_at TIMESTAMPTZ,
                                 created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                 updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                 CONSTRAINT uq_company_review_author UNIQUE (company_id, author_user_id)
);

CREATE INDEX idx_company_reviews_company ON company_reviews (company_id, created_at DESC);