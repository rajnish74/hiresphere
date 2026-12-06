# HireSphere — Database Schema & Flyway Migration Ledger

HireSphere uses **PostgreSQL 17** with **Flyway** versioned migrations (`V1` through `V37`) and Hibernate 7 schema validation (`ddl-auto: validate` in production). All core entities use soft-delete (`deleted = false` via `@SQLRestriction`) and UTC `TIMESTAMPTZ` audit timestamps.

---

## 1. Core Entity-Relationship Diagram

```mermaid
erDiagram
    USERS ||--o{ USER_OAUTH_ACCOUNTS : "links"
    USERS ||--o| CANDIDATE_PROFILES : "owns"
    USERS ||--o| CANDIDATE_GITHUB_PROFILES : "syncs"
    USERS ||--o{ JOB_ALERTS : "subscribes"
    USERS ||--o{ SKILL_ASSESSMENTS : "takes"
    USERS ||--o{ MOCK_INTERVIEW_SESSIONS : "practices"
    USERS ||--o| COMPANIES : "owns"
    COMPANIES ||--o{ COMPANY_TEAM_MEMBERS : "collaborates"
    COMPANIES ||--o{ COMPANY_EMAIL_TEMPLATES : "saves"
    COMPANIES ||--o{ JOBS : "publishes"
    JOBS ||--o| JOB_EMBEDDINGS : "indexed_by"
    JOBS ||--o| SCREENING_TESTS : "configures"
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

## 2. Domain-Grouped Flyway Migration Ledger (`V1`–`V37`)

### Identity, Auth & OAuth2
| Migration | Tables / Changes | Purpose |
| :--- | :--- | :--- |
| `V1`–`V3`, `V13` | `users` | Core accounts, roles (`CANDIDATE`, `RECRUITER`, `ADMIN`), `token_version`, `last_login_at`, soft-delete |
| `V4`, `V11` | `refresh_tokens`, `auth_tokens` | Refresh token family rotation, email verification, password reset tokens |
| `V30` | `user_oauth_accounts` | Google & GitHub OAuth2 account linking (`UNIQUE(provider, provider_user_id)`) |

### Candidate Profile, Portfolio & Assessments
| Migration | Tables / Changes | Purpose |
| :--- | :--- | :--- |
| `V5`, `V6`, `V14` | `candidate_profiles`, `experiences`, `educations`, `projects`, `skills`, `candidate_skills` | Full 360° candidate profile, work history, education, portfolio, normalized skills |
| `V15` | `profile_views` | Deduplicated recruiter profile-view tracking per day |
| `V26` | `skill_assessments`, `skill_assessment_questions` | Server-graded MCQ quizzes & Verified Skill Badges |
| `V27` | `media_assets` | Persistent user avatar & company logo storage metadata |
| `V28` | `candidate_ai_settings` | Explicit candidate opt-in/opt-out for AI profile review |
| `V34` | `candidate_github_profiles` | Cached GitHub repos, stars, followers, and top languages |

### Companies, Jobs, Semantic Search & Alerts
| Migration | Tables / Changes | Purpose |
| :--- | :--- | :--- |
| `V7`, `V8`, `V17`, `V18` | `companies`, `jobs`, `job_skills` | Employer verification workflow, job postings, search indexes, application counters, salary periods (`salary_max_annual`) |
| `V25` | `job_embeddings` | Stored Gemini embedding vectors for hybrid semantic job search |
| `V33` | `job_alerts` | Candidate saved job alerts with keywords, location, work mode, min CTC, match counter |
| `V35` | `company_email_templates` | Reusable company email templates with `{{candidateName}}`/`{{jobTitle}}` variables |
| `V36` | `company_candidate_tags`, `job_reengagement_invites` | Private Talent Pool tags and 1-click re-engagement job invitations |
| `V37` | `company_team_members` | Multi-role company workspace membership (`OWNER`, `HIRING_MANAGER`, `INTERVIEWER`) |

### ATS Applications, Screening, Interviews, Scorecards & Offers
| Migration | Tables / Changes | Purpose |
| :--- | :--- | :--- |
| `V9`, `V16` | `applications`, `application_status_history` | Application lifecycle (`APPLIED` → `SHORTLISTED` → `INTERVIEW` → `OFFER` → `HIRED` / `REJECTED` / `WITHDRAWN`) |
| `V22` | `interviews`, `interview_slots` | Multi-slot interview scheduling, confirmation, cancellation, `.ics` generation |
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
- **Uniqueness Guards:** Composite unique constraints prevent duplicate applications (`job_id, candidate_user_id`), duplicate OAuth links (`provider, provider_user_id`), duplicate team invites (`company_id, member_email`), and duplicate daily profile views.
- **Query Indexing:** Dedicated B-tree indexes on foreign keys (`application_id`, `company_id`, `candidate_user_id`), active flags (`job_alerts.active`), and public job search predicates (`status`, `hidden`, `salary_max_annual`).
- **Explicit Column Mapping:** All JPA entities define explicit snake_case `@Column(name = "...")` mappings to maintain strict compatibility with Hibernate 7 physical naming and Flyway validation.
