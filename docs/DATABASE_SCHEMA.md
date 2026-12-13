# HireSphere — Database Schema & Flyway Migration Ledger

HireSphere uses **PostgreSQL 17** with **Flyway** versioned migrations (`V1` through `V42`) and Hibernate 7 schema validation (`ddl-auto: validate` in production). All core entities use soft-delete (`deleted = false` via `@SQLRestriction`) and UTC `TIMESTAMPTZ` audit timestamps.

---

## 1. Core Entity-Relationship Diagram

```mermaid
erDiagram
    USERS ||--o{ USER_OAUTH_ACCOUNTS : "links"
    USERS ||--o| USER_MFA : "secures"
    USERS ||--o{ USER_MFA_BACKUP_CODES : "recovers"
    USERS ||--o| CANDIDATE_PROFILES : "owns"
    USERS ||--o| CANDIDATE_GITHUB_PROFILES : "syncs"
    USERS ||--o{ CAREER_COACH_MESSAGES : "chats_with_ai"
    USERS ||--o{ JOB_ALERTS : "subscribes"
    USERS ||--o{ SKILL_ASSESSMENTS : "takes"
    USERS ||--o{ MOCK_INTERVIEW_SESSIONS : "practices"
    USERS ||--o| COMPANIES : "owns"
    COMPANIES ||--o{ COMPANY_TEAM_MEMBERS : "collaborates"
    COMPANIES ||--o{ COMPANY_EMAIL_TEMPLATES : "saves"
    COMPANIES ||--o{ WEBHOOK_ENDPOINTS : "integrates"
    WEBHOOK_ENDPOINTS ||--o{ WEBHOOK_DELIVERIES : "logs"
    COMPANIES ||--o{ JOBS : "publishes"
    JOBS ||--o| JOB_EMBEDDINGS : "indexed_by"
    JOBS ||--o| SCREENING_TESTS : "configures"
    JOBS ||--o{ REFERRALS : "invites"
    JOBS ||--o{ APPLICATIONS : "receives"
    USERS ||--o{ APPLICATIONS : "submits"
    APPLICATIONS ||--o{ APPLICATION_STATUS_HISTORY : "tracks"
    APPLICATIONS ||--o{ APPLICATION_MESSAGES : "chats"
    APPLICATIONS ||--o{ INTERVIEWS : "schedules"
    INTERVIEWS ||--o{ INTERVIEW_SLOTS : "offers"
    APPLICATIONS ||--o{ INTERVIEW_SCORECARDS : "evaluated_by"
    APPLICATIONS ||--o| JOB_OFFERS : "extends"
    APPLICATIONS ||--o| SCREENING_ATTEMPTS : "tested_by"
```

---

## 2. Domain-Grouped Flyway Migration Ledger (`V1`–`V42`)

### Identity, Auth, OAuth2 & TOTP MFA
| Migration | Tables / Changes | Purpose |
| :--- | :--- | :--- |
| `V1`–`V3`, `V13` | `users` | Core accounts, roles (`CANDIDATE`, `RECRUITER`, `ADMIN`), `token_version`, `last_login_at`, soft-delete |
| `V4`, `V11` | `refresh_tokens`, `auth_tokens` | Refresh token family rotation, email verification, password reset tokens |
| `V30` | `user_oauth_accounts` | Google & GitHub OAuth2 account linking (`UNIQUE(provider, provider_user_id)`) |
| `V39` | `user_mfa`, `user_mfa_backup_codes` | AES-256-GCM encrypted TOTP secret, `enabled`, `last_used_step` replay guard, and SHA-256 hashed single-use backup codes |

### Candidate Profile, Portfolio, Assessments & AI Coach
| Migration | Tables / Changes | Purpose |
| :--- | :--- | :--- |
| `V5`, `V6`, `V14` | `candidate_profiles`, `experience`, `education`, `projects`, `skills`, `candidate_skills` | Full 360° candidate profile, work history, education, portfolio, normalized skills |
| `V15` | `profile_views` | Deduplicated recruiter profile-view tracking per day |
| `V26` | `skill_assessments`, `skill_assessment_questions` | Server-graded MCQ quizzes & Verified Skill Badges |
| `V27` | `media_assets` | Persistent user avatar & company logo storage metadata |
| `V28` | `candidate_ai_settings` | Explicit candidate opt-in/opt-out for AI profile review |
| `V34` | `candidate_github_profiles` | Cached GitHub repos, stars, followers, and top languages |
| `V41` | `career_coach_messages` | Persistent candidate AI Career Coach chat turns (`USER` / `ASSISTANT`) indexed by `(user_id, created_at DESC)` |

### Companies, Jobs, Semantic Search, Alerts, Referrals & Webhooks
| Migration | Tables / Changes | Purpose |
| :--- | :--- | :--- |
| `V7`, `V8`, `V17`, `V18` | `companies`, `jobs`, `job_skills` | Employer verification workflow, job postings, search indexes, application counters, salary periods (`salary_max_annual`) |
| `V25` | `job_embeddings` | Stored Gemini embedding vectors for hybrid semantic job search |
| `V33` | `job_alerts` | Candidate saved job alerts with keywords, location, work mode, min CTC, match counter |
| `V35` | `company_email_templates` | Reusable company email templates with `{{candidateName}}`/`{{jobTitle}}` variables |
| `V36` | `company_candidate_tags`, `job_reengagement_invites` | Private Talent Pool tags and 1-click re-engagement job invitations |
| `V37` | `company_team_members` | Multi-role company workspace membership (`OWNER`, `HIRING_MANAGER`, `INTERVIEWER`) |
| `V40` | `webhook_endpoints`, `webhook_deliveries` | Company outbound webhook URLs, `whsec_` signing secrets, subscribed events, delivery attempts, HTTP statuses & backoff retry timestamps |
| `V42` | `referrals` | Company-scoped recruiter referrals (`REF-XXXXXXXX` unique code, `INVITED`/`CLAIMED`/`HIRED` lifecycle, unique index on `(referrer_user_id, job_id, LOWER(candidate_email))`) |

### ATS Applications, Screening, Interviews, Scorecards & Offers
| Migration | Tables / Changes | Purpose |
| :--- | :--- | :--- |
| `V9`, `V16` | `applications`, `application_status_history` | Application lifecycle (`APPLIED` → `SHORTLISTED` → `INTERVIEW` → `OFFER` → `HIRED` / `REJECTED` / `WITHDRAWN`) |
| `V22`, `V38` | `interviews`, `interview_slots` | Multi-slot interview scheduling, confirmation, cancellation, `.ics` generation, and unique shareable `room_code` (`hs-xxxx-xxxx`) |
| `V23` | `application_messages` | Application-scoped Recruiter ↔ Candidate real-time chat |
| `V24` | `mock_interview_sessions`, `mock_interview_turns` | 5-turn Gemini AI Mock Interview sessions & per-turn scores/feedback |
| `V29` | `screening_tests`, `screening_questions`, `screening_attempts` | Per-job Round 1 Screening OA with tab-switch proctoring & auto-shortlist |
| `V31` | `interview_scorecards` | Multi-round structured rubric ratings (1–5) & `STRONG_HIRE`/`HIRE`/`LEAN_NO`/`NO_HIRE` verdicts |
| `V32` | `job_offers` | Digital job offers, CTC/joining terms, expiry, candidate digital signature, auto-`HIRED` sync |

### Notifications, AI Governance & Admin Ops
| Migration | Tables / Changes | Purpose |
| :--- | :--- | :--- |
| `V10`, `V19`, `V20` | `email_logs`, `in_app_notifications`, `notification_preferences` | Delivery audit trail, real-time bell notifications, per-channel user preferences |
| `V12` | `audit_logs`, `job_reports` | Admin governance audit ledger and candidate job-abuse reports |
| `V21` | `ai_usage_logs` | Token usage, latency, cache hit rate, and error telemetry for Gemini calls |
| `V33` *(Platform)* | `platform_feature_flags` | Live admin feature toggles and global announcement banner state |

---

## 3. Data Integrity & Performance Design
- **Uniqueness Guards:** Composite unique constraints prevent duplicate applications (`job_id, candidate_user_id`), duplicate OAuth links (`provider, provider_user_id`), duplicate team invites (`company_id, member_email`), duplicate referrals (`referrer_user_id, job_id, LOWER(candidate_email)`), unique interview `room_code`, unique `referral_code`, and duplicate daily profile views.
- **Query & Partial Indexing:** Dedicated B-tree indexes on foreign keys (`application_id`, `company_id`, `candidate_user_id`), active flags (`job_alerts.active`), chat recency (`career_coach_messages(user_id, created_at DESC)`), public job search predicates (`status`, `hidden`, `salary_max_annual`), plus PostgreSQL **partial indexes** on `user_mfa_backup_codes(user_id) WHERE used_at IS NULL` and `webhook_deliveries(next_retry_at) WHERE status = 'RETRYING'`.
- **Explicit Column Mapping:** All JPA entities define explicit snake_case `@Column(name = "...")` mappings to maintain strict compatibility with Hibernate 7 physical naming and Flyway validation.