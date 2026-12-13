ALTER TABLE onboarding_tasks
    ADD COLUMN requires_attachment     BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN attachment_storage_key  VARCHAR(255),
    ADD COLUMN attachment_file_name    VARCHAR(255),
    ADD COLUMN attachment_content_type VARCHAR(100);

-- Existing candidate document & compliance tasks ko document-required mark kar do
UPDATE onboarding_tasks
SET requires_attachment = TRUE
WHERE owner_type = 'CANDIDATE'
  AND category IN ('DOCUMENTS', 'COMPLIANCE');