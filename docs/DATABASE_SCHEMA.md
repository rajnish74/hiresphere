# HireSphere — Database Schema & Migration Ledger

| | |
| :--- | :--- |
| **Engine** | PostgreSQL 17 |
| **Migrations** | Flyway `V1`–`V57` in `src/main/resources/db/migration` (sequential, no gaps) |
| **Tables created** | 70 |
| **ORM** | Hibernate 7 / Spring Data JPA, `ddl-auto: validate`, `open-in-view: false` |
| **Conventions** | `snake_case`; `TIMESTAMPTZ` (UTC) audit columns via `BaseEntity`; soft-delete on core entities; surrogate `BIGINT` ids (UUID keys for stored files) |

> **Rules.** (1) Never edit an applied migration — add `V<n+1>`. (2) Every schema change ships with its entity change in the same PR; the app refuses to boot on a mismatch (`validate`). (3) Destructive changes follow expand → migrate → contract across two releases. (4) Reference data (skill graph, feature flags) lives in migrations so environments stay identical.

---

## 1. Domain map

| Domain | Tables |
| :--- | :--- |
| **Identity & security** | `users`, `refresh_tokens`, `auth_tokens`, `user_oauth_accounts`, `user_mfa`, `user_mfa_backup_codes` |
| **Candidate** | `candidate_profiles`, `skills`, `candidate_skills`, `education`, `experience`, `projects`, `saved_jobs`, `job_alerts`, `profile_views`, `candidate_github_profiles`, `candidate_ai_settings`, `career_coach_messages`, `media_assets` |
| **Employer & jobs** | `companies`, `jobs`, `job_skills`, `job_embeddings`, `job_reports`, `company_team_members`, `company_email_templates`, `company_career_pages`, `company_reviews`, `company_subscriptions`, `subscription_events` |
| **Applications** | `applications`, `application_status_history`, `application_messages`, `referrals`, `company_candidate_tags`, `job_reengagement_invites` |
| **Assessment** | `job_screening_tests`, `job_screening_questions`, `screening_assignments`, `skill_assessments`, `skill_assessment_questions`, `proctoring_events`, `proctoring_reports`, `work_sample_assignments`, `behavioral_assessments`, `mock_interviews`, `mock_interview_turns` |
| **Interviewing & offers** | `interviews`, `interview_slots`, `interview_scorecards`, `interview_transcript_summaries`, `job_offers`, `reference_checks`, `onboarding_plans`, `onboarding_tasks`, `outreach_sequences`, `outreach_sequence_steps`, `outreach_enrollments`, `outreach_delivery_logs` |
| **Platform** | `notifications`, `notification_opt_outs`, `email_log`, `audit_logs`, `ai_usage`, `platform_feature_flags`, `webhook_endpoints`, `webhook_deliveries`, `skill_nodes`, `skill_edges`, `stored_files` |

## 2. Core ER diagram

```mermaid
erDiagram
    USERS ||--o{ REFRESH_TOKENS : has
    USERS ||--o{ AUTH_TOKENS : "verify/reset"
    USERS ||--o{ USER_OAUTH_ACCOUNTS : links
    USERS ||--o| USER_MFA : secures
    USER_MFA ||--o{ USER_MFA_BACKUP_CODES : recovers
    USERS ||--o| CANDIDATE_PROFILES : owns
    CANDIDATE_PROFILES ||--o{ CANDIDATE_SKILLS : lists
    SKILLS ||--o{ CANDIDATE_SKILLS : ""
    CANDIDATE_PROFILES ||--o{ EXPERIENCE : has
    CANDIDATE_PROFILES ||--o{ EDUCATION : has
    CANDIDATE_PROFILES ||--o{ PROJECTS : has
    USERS ||--o| COMPANIES : "recruiter owns"
    COMPANIES ||--o{ COMPANY_TEAM_MEMBERS : staffs
    COMPANIES ||--o| COMPANY_SUBSCRIPTIONS : bills
    COMPANIES ||--o{ JOBS : publishes
    JOBS ||--o{ JOB_SKILLS : requires
    SKILLS ||--o{ JOB_SKILLS : ""
    JOBS ||--o| JOB_EMBEDDINGS : indexed
    JOBS ||--o| JOB_SCREENING_TESTS : screens
    USERS ||--o{ APPLICATIONS : submits
    JOBS ||--o{ APPLICATIONS : receives
    APPLICATIONS ||--o{ APPLICATION_STATUS_HISTORY : tracks
    APPLICATIONS ||--o{ APPLICATION_MESSAGES : chats
    APPLICATIONS ||--o{ INTERVIEWS : schedules
    INTERVIEWS ||--o{ INTERVIEW_SLOTS : offers
    APPLICATIONS ||--o{ INTERVIEW_SCORECARDS : evaluated
    APPLICATIONS ||--o| JOB_OFFERS : extends
    APPLICATIONS ||--o| ONBOARDING_PLANS : onboards
    ONBOARDING_PLANS ||--o{ ONBOARDING_TASKS : contains
    APPLICATIONS ||--o{ REFERENCE_CHECKS : verifies
    COMPANIES ||--o{ WEBHOOK_ENDPOINTS : integrates
    WEBHOOK_ENDPOINTS ||--o{ WEBHOOK_DELIVERIES : logs
    SKILL_NODES ||--o{ SKILL_EDGES : "source/target"
    USERS ||--o{ NOTIFICATIONS : receives
```

> For an always-correct, column-level data dictionary, generate it from the live schema (`pg_dump --schema-only`, SchemaSpy or DBeaver) rather than copying it by hand.

## 3. Notable design points

- **Applications** — unique index `uk_applications_job_candidate` on (`job_id`, `candidate_user_id`) prevents double-apply; `applications_count` on `jobs` (V17) is a denormalised counter; every transition writes `application_status_history`.
- **Skill graph (V51)** — `skill_nodes` (51 rows: slug, display name, category, aliases) and `skill_edges` (72 rows: `relation_type` ∈ `IMPLIES|RELATED_TO|PREREQUISITE_OF`, `weight`) seeded in-migration; alias resolution happens in memory.
- **Salary** — `jobs.salary_*` plus `salary_period` (V18) normalise to annual for percentile queries.
- **Tokens** — `auth_tokens` and `refresh_tokens` store only SHA-256 hashes with `expires_at` and `used_at` / `revoked_at`; cleaned by `TokenCleanupJob`.
- **MFA** — `user_mfa` stores an AES-GCM encrypted secret; backup codes are hashed.
- **AI** — `ai_usage` records feature, tokens, status and latency per user (90-day retention); `candidate_ai_settings` stores consent.
- **File storage** — `media_assets` stores metadata and, since V56, optional `data BYTEA`; `stored_files` (V57) holds resume/attachment bytes when `STORAGE_TYPE=database`. With `STORAGE_TYPE=local`, files live on disk and only keys are stored.
- **Multi-tenancy** — tenant = `companies.id`; tenant-owned tables carry `company_id` (directly or via `job_id`). Isolation is enforced in services (`TenantGuard`, ownership checks); row-level security is a candidate future hardening step.

## 4. Migration ledger

| Ver | Description | Tables created | Tables altered |
| :--- | :--- | :--- | :--- |
| V1 | `create_users_table` | `users` | — |
| V2 | `add_phone_to_users` | — | `users` |
| V3 | `add_base_columns_to_users` | — | `users` |
| V4 | `create_refresh_tokens` | `refresh_tokens` | — |
| V5 | `create_candidate_profile` | `skills`, `candidate_profiles`, `candidate_skills`, `education`, `experience` | — |
| V6 | `create_projects` | `projects` | — |
| V7 | `create_companies_and_jobs` | `companies`, `jobs`, `job_skills` | — |
| V8 | `add_public_search_indexes` | — | — |
| V9 | `create_applications` | `applications`, `application_status_history` | — |
| V10 | `create_email_log` | `email_log` | — |
| V11 | `email_verification_and_auth_tokens` | `auth_tokens` | `users` |
| V12 | `admin_module` | `audit_logs` | `jobs`, `users` |
| V13 | `add_last_login` | — | `users` |
| V14 | `candidate_extras` | `saved_jobs`, `job_reports`, `notification_opt_outs` | — |
| V15 | `profile_views` | `profile_views` | — |
| V16 | `apply_wizard_fields` | — | `applications` |
| V17 | `job_applications_counter` | — | `jobs` |
| V18 | `salary_period` | — | `jobs` |
| V19 | `notifications` | `notifications` | — |
| V20 | `notification_channels` | — | `notification_opt_outs` |
| V21 | `ai_usage` | `ai_usage` | — |
| V22 | `create_interviews` | `interviews`, `interview_slots` | — |
| V23 | `create_application_messages` | `application_messages` | — |
| V24 | `create_mock_interviews` | `mock_interviews`, `mock_interview_turns` | — |
| V25 | `create_job_embeddings` | `job_embeddings` | — |
| V26 | `create_skill_assessments` | `skill_assessments`, `skill_assessment_questions` | — |
| V27 | `create_media_assets` | `media_assets` | — |
| V28 | `candidate_ai_settings` | `candidate_ai_settings` | — |
| V29 | `create_screening_tests` | `job_screening_tests`, `job_screening_questions`, `screening_assignments` | — |
| V30 | `create_user_oauth_accounts` | `user_oauth_accounts` | — |
| V31 | `create_interview_scorecards` | `interview_scorecards` | — |
| V32 | `create_job_offers` | `job_offers` | — |
| V33 | `create_job_alerts` | `job_alerts` | — |
| V34 | `create_platform_flags` | `platform_feature_flags` | — |
| V35 | `create_candidate_github_profiles` | `candidate_github_profiles` | — |
| V36 | `create_email_templates` | `company_email_templates` | — |
| V37 | `create_talent_pool` | `company_candidate_tags`, `job_reengagement_invites` | — |
| V38 | `create_company_team_members` | `company_team_members` | — |
| V39 | `interview_room_code` | — | `interviews` |
| V40 | `create_mfa_tables` | `user_mfa`, `user_mfa_backup_codes` | — |
| V41 | `create_webhooks` | `webhook_endpoints`, `webhook_deliveries` | — |
| V42 | `create_career_coach_messages` | `career_coach_messages` | — |
| V43 | `create_referrals` | `referrals` | — |
| V44 | `create_onboarding` | `onboarding_plans`, `onboarding_tasks` | — |
| V45 | `onboarding_task_attachments` | — | `onboarding_tasks` |
| V46 | `onboarding_review_status` | — | `onboarding_tasks` |
| V47 | `create_career_pages_and_reviews` | `company_career_pages`, `company_reviews` | — |
| V48 | `create_interview_transcript_summaries` | `interview_transcript_summaries` | — |
| V49 | `create_outreach_sequences` | `outreach_sequences`, `outreach_sequence_steps`, `outreach_enrollments`, `outreach_delivery_logs` | — |
| V50 | `create_reference_checks` | `reference_checks` | — |
| V51 | `create_skill_graph_ontology` | `skill_nodes`, `skill_edges` | — |
| V52 | `create_proctoring_telemetry` | `proctoring_events`, `proctoring_reports` | — |
| V53 | `create_work_sample_projects` | `work_sample_assignments` | — |
| V54 | `create_behavioral_assessments` | `behavioral_assessments` | — |
| V55 | `create_company_subscriptions` | `company_subscriptions`, `subscription_events` | — |
| V56 | `add_media_asset_bytes` | — | `media_assets` |
| V57 | `create_stored_files` | `stored_files` | — |

## 5. Operating procedures

| Task | Command / guidance |
| :--- | :--- |
| Create migration | `src/main/resources/db/migration/V58__short_description.sql` (double underscore, imperative description) |
| Inspect state | `SELECT * FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 5;` |
| Backup | `pg_dump -Fc -h <host> -U <user> hiresphere > hiresphere_$(date +%F).dump` |
| Restore | `pg_restore -c -d hiresphere hiresphere_YYYY-MM-DD.dump` |
| Fix failed migration | Repair manually in a maintenance window, then `flyway repair`; never edit applied files |
| Index review candidates | `applications(job_id, status)`, `notifications(user_id, read)`, `job_alerts(user_id)`, `profile_views(candidate_id, viewed_at)` — verify with `EXPLAIN ANALYZE` first |
| Retention | `notifications`, `profile_views`, `ai_usage` have cleanup jobs; define retention for `email_log`, `audit_logs`, `webhook_deliveries`, `proctoring_events`, `stored_files` |
