CREATE TABLE company_candidate_tags (
                                        id BIGSERIAL PRIMARY KEY,
                                        company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
                                        candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                        tag_label VARCHAR(50) NOT NULL,
                                        created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                        CONSTRAINT uq_company_candidate_tag UNIQUE (company_id, candidate_user_id, tag_label)
);

CREATE TABLE job_reengagement_invites (
                                          id BIGSERIAL PRIMARY KEY,
                                          company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
                                          candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                          job_id BIGINT NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
                                          job_title VARCHAR(150) NOT NULL,
                                          message VARCHAR(1000),
                                          invited_by_user_id BIGINT NOT NULL,
                                          created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_talent_tags_lookup ON company_candidate_tags(company_id, candidate_user_id);
CREATE INDEX idx_talent_invites_lookup ON job_reengagement_invites(company_id, candidate_user_id);