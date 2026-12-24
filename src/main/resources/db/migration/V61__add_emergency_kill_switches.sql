INSERT INTO platform_feature_flags (flag_key, label, description, enabled, updated_by, updated_at)
VALUES
    (
        'REGISTRATION_ENABLED',
        'New User Registrations',
        'Allow new candidates and recruiters to sign up. Disable immediately during bot or spam signup spikes.',
        TRUE,
        'System',
        now()
    ),
    (
        'JOB_POSTING_ENABLED',
        'Recruiter Job Posting',
        'Allow employers to create and publish new job openings. Existing pipelines remain unaffected when disabled.',
        TRUE,
        'System',
        now()
    ),
    (
        'BILLING_CHECKOUT_ENABLED',
        'Subscription Billing Checkout',
        'Allow recruiters to start new subscription checkout orders. Existing invoices and plans remain accessible.',
        TRUE,
        'System',
        now()
    )
    ON CONFLICT (flag_key) DO NOTHING;
