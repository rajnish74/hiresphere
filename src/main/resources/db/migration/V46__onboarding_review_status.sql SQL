ALTER TABLE onboarding_tasks
    ADD COLUMN review_status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    ADD COLUMN review_note   VARCHAR(500);

UPDATE onboarding_tasks
SET review_status = 'VERIFIED'
WHERE completed = TRUE;

UPDATE onboarding_tasks
SET review_status = 'SUBMITTED'
WHERE completed = FALSE
  AND attachment_storage_key IS NOT NULL;