CREATE TABLE platform_feature_flags (
                                        flag_key VARCHAR(60) PRIMARY KEY,
                                        label VARCHAR(120) NOT NULL,
                                        description VARCHAR(300) NOT NULL,
                                        enabled BOOLEAN NOT NULL DEFAULT TRUE,
                                        payload_text VARCHAR(500),
                                        updated_by VARCHAR(120),
                                        updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO platform_feature_flags (flag_key, label, description, enabled, payload_text, updated_by)
VALUES
    ('AI_MOCK_INTERVIEW', 'AI Mock Interview Room', 'Allow candidates to launch live Gemini voice & webcam mock interviews.', TRUE, NULL, 'System'),
    ('AI_RESUME_SCAN', 'ATS Resume PDF Critic', 'Enable AI-powered ATS resume scoring and PDF feedback.', TRUE, NULL, 'System'),
    ('AI_JD_GENERATOR', 'Recruiter AI JD Writer', 'Allow recruiters to draft job descriptions using Gemini AI.', TRUE, NULL, 'System'),
    ('AI_INTERVIEW_KIT', 'Dual AI Interview Kit', 'Enable AI interview question kits for recruiters and prep guides for candidates.', TRUE, NULL, 'System'),
    ('JOB_ALERTS_EMAIL', 'Job Alert Emails', 'Send automatic email alerts to candidates when matching jobs are published.', TRUE, NULL, 'System'),
    ('MAINTENANCE_BANNER', 'Global Announcement Banner', 'Display a live top announcement or maintenance banner across all portals.', FALSE, 'Scheduled platform maintenance tonight at 11:30 PM IST. Core browsing remains available.', 'System')
    ON CONFLICT (flag_key) DO NOTHING;