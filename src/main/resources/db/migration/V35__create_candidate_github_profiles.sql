CREATE TABLE candidate_github_profiles (
                                           user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
                                           username VARCHAR(80) NOT NULL,
                                           profile_url VARCHAR(255) NOT NULL,
                                           avatar_url VARCHAR(500),
                                           bio VARCHAR(400),
                                           public_repos INT NOT NULL DEFAULT 0,
                                           followers INT NOT NULL DEFAULT 0,
                                           total_stars INT NOT NULL DEFAULT 0,
                                           top_languages VARCHAR(255),
                                           top_repos_json TEXT,
                                           synced_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);