CREATE TABLE company_team_members (
                                      id BIGSERIAL PRIMARY KEY,
                                      company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
                                      user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
                                      member_email VARCHAR(150) NOT NULL,
                                      member_name VARCHAR(120),
                                      team_role VARCHAR(30) NOT NULL,
                                      status VARCHAR(20) NOT NULL,
                                      invite_token VARCHAR(80) UNIQUE,
                                      invited_by_user_id BIGINT NOT NULL,
                                      created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                      accepted_at TIMESTAMPTZ,
                                      CONSTRAINT uq_company_team_email UNIQUE (company_id, member_email)
);

CREATE INDEX idx_company_team_company ON company_team_members(company_id);
CREATE INDEX idx_company_team_user ON company_team_members(user_id);