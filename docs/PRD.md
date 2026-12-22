# HireSphere — Product Requirements Document (PRD)

| Field | Value |
| :--- | :--- |
| **Product** | HireSphere — AI-assisted hiring, assessment and live-interview platform |
| **Document version** | 3.0 (19 Dec 2026) |
| **Owner** | Product / Engineering |
| **Status** | Backend feature-complete for MVP (Flyway V1–V57); deployed |
| **Related docs** | [Architecture](ARCHITECTURE.md) · [API](API_REFERENCE.md) · [Database](DATABASE_SCHEMA.md) · [Roadmap](ROADMAP.md) |

> **Reading guide.** Every requirement has an ID, a priority (**P0** must, **P1** should, **P2** could) and a delivery status: ✅ delivered · 🚧 partially delivered · ⬜ planned. Acceptance criteria are written to be testable.

---

## 1. Vision & problem

**Vision.** One platform where a hiring team goes from "we need an engineer" to a signed offer and a prepared first day — with fair, explainable, AI-assisted decisions and a respectful candidate experience.

| For hiring teams | For candidates |
| :--- | :--- |
| 5–8 disconnected tools (job board, spreadsheet, test platform, video, e-sign) | No visibility into application status |
| Inconsistent, unstructured interview feedback | Unverified skill claims; keyword-only ATS filtering |
| Slow triage of high-volume applicants | Ghosting; rejections without actionable feedback |
| Undocumented or biased decisions | Opaque salaries |

## 2. Goals, non-goals, success metrics

### Goals
1. End-to-end workflow: **Job → Apply → Screen → Interview → Scorecard → Offer → Onboard**.
2. **Explainable matching** — every score comes with a skill-level breakdown.
3. **Safe AI** — no invented facts, PII redaction, quotas, graceful fallback when the model is unavailable.
4. **Multi-company collaboration** with role-based access and audit trails.
5. A modular codebase that can be split into services without rewriting domain logic.

### Non-goals
- Not a social network (no feed or followers).
- Not an HRIS/payroll: scope ends at an accepted offer and the onboarding checklist; external systems integrate via webhooks.
- No automated final hiring decisions: AI assists, humans decide.
- Only approved companies can publish jobs.

### Success metrics (pilot targets)

| Metric | Target | Source |
| :--- | :--- | :--- |
| Time-to-first-response for applicants | ≤ 3 days median | `application_status_history` |
| Recruiter triage time per applicant | −40 % vs baseline | pilot survey + analytics |
| Applications with scorecards before offer | ≥ 80 % | `interview_scorecards` |
| AI feature success rate (valid, non-fallback) | ≥ 95 % | `ai_usage`, AI metrics |
| API p95 latency (read endpoints) | < 300 ms | Prometheus histogram |
| Availability | 99.5 % | health probes |

## 3. Personas & access model

| Persona | System role | Primary jobs-to-be-done |
| :--- | :--- | :--- |
| **Candidate** | `CANDIDATE` | Find relevant jobs, apply quickly, prove skills, prepare for interviews, track status |
| **Employer owner** | `RECRUITER` + workspace `OWNER` | Verify company, manage team/billing/webhooks, publish jobs |
| **Hiring manager** | `RECRUITER` + `HIRING_MANAGER` | Run the pipeline, schedule, evaluate, send offers |
| **Interviewer** | `RECRUITER` + `INTERVIEWER` | Conduct interviews, submit scorecards |
| **Platform admin** | `ADMIN` | Verify companies, moderate, operate the platform |
| **External referee** | none (magic link) | Submit a reference without an account |

### Capability matrix

| Capability | Candidate | Owner | Hiring mgr | Interviewer | Admin |
| :--- | :---: | :---: | :---: | :---: | :---: |
| Browse jobs, search, salary insights | ✔ | ✔ | ✔ | ✔ | ✔ |
| Apply, withdraw, message recruiter | ✔ | — | — | — | — |
| AI resume / cover-letter / coach / mock interview | ✔ | — | — | — | — |
| Edit company profile, webhooks, team, billing | — | ✔ | — | — | moderate |
| Create / publish / close jobs | — | ✔ | ✔ | — | moderate |
| Move pipeline stages, bulk actions, send offers | — | ✔ | ✔ | — | read-only |
| View candidates, AI kit, rooms, scorecards | own only | ✔ | ✔ | ✔ | read-only |
| Verify companies, feature flags, audit logs | — | — | — | — | ✔ |

Workspace roles are enforced by `WorkspaceRbacInterceptor`; global roles by `@PreAuthorize`.

---

## 4. Functional requirements

### FR-1 Identity & access
| ID | Requirement | Pri | Status |
| :--- | :--- | :---: | :---: |
| FR-1.1 | Register/login with email + password; BCrypt; password policy; email verification | P0 | ✅ |
| FR-1.2 | Account lockout after 5 failed attempts for 15 minutes | P0 | ✅ |
| FR-1.3 | 15-minute access token + rotating 7-day refresh token; logout and logout-all (token-version bump) | P0 | ✅ |
| FR-1.4 | Password reset / email verification via single-use hashed tokens with TTL | P0 | ✅ |
| FR-1.5 | Google & GitHub sign-in with single-use CSRF `state` and server-side code exchange | P1 | ✅ |
| FR-1.6 | TOTP 2FA with encrypted secret, backup codes, two-step login | P1 | ✅ |
| FR-1.7 | `ADMIN` cannot be created via signup/OAuth; seeded from environment | P0 | ✅ |
| FR-1.8 | Sliding-window rate limits (Redis-backed, with an in-memory per-instance fallback) on credential, AI, code-run and write endpoints, returning `429` + `Retry-After` | P0 | ✅ |
| FR-1.9 | Rate limits keyed by a trusted client address (spoofed `X-Forwarded-For` ignored) and covering register, login, forgot/reset password, resend-verification and MFA login | P1 | ✅ |

*Acceptance (FR-1.8):* the 11th `POST /auth/login` from one IP within 60 s returns `429` with `Retry-After`; limits are shared across replicas.

### FR-2 Job discovery
| ID | Requirement | Pri | Status |
| :--- | :--- | :---: | :---: |
| FR-2.1 | Public job list with pagination, filters (skills, work mode, type, salary, location, experience) and facets | P0 | ✅ |
| FR-2.2 | Hybrid semantic (embedding) + keyword search | P1 | ✅ |
| FR-2.3 | Salary insights (P25/P50/P75) by role/location/experience | P2 | ✅ |
| FR-2.4 | Saved jobs and saved-search job alerts (max 10 per candidate) with in-app and email notification | P1 | ✅ |
| FR-2.5 | Personalised recommendations from profile skills/experience, Redis-cached (5 min TTL) | P1 | ✅ |
| FR-2.6 | Job detail shows skill-graph match for signed-in candidates | P1 | ✅ |
| FR-2.7 | Report a job; admin moderation with notifications | P1 | ✅ |

### FR-3 Candidate profile & AI assistance
| ID | Requirement | Pri | Status |
| :--- | :--- | :---: | :---: |
| FR-3.1 | Structured profile, resume upload (PDF ≤ 5 MB), completeness score, visibility settings | P0 | ✅ |
| FR-3.2 | Resume parser pre-fills profile — experience, education, projects (name, description, tech stack, URL), skills — as a preview the user confirms; PII redaction and consent setting | P1 | ✅ |
| FR-3.3 | Per-job cover letter, tailored headline, ATS keyword gaps | P1 | ✅ |
| FR-3.4 | ATS-style resume scan | P2 | ✅ |
| FR-3.5 | Streaming Career Coach with persisted history | P2 | ✅ |
| FR-3.6 | AI mock interview (5 turns) with scoring and delivery/filler-word analytics | P2 | ✅ |
| FR-3.7 | Skill assessments yielding verified badges | P2 | ✅ |
| FR-3.8 | GitHub profile sync | P2 | ✅ |

*AI safety acceptance (FR-3.x, FR-4.x):* outputs are schema-validated; any skill or fact absent from the source is rejected and replaced by a deterministic fallback; per-user (10/min, 50 k tokens/day) and global (1 M tokens/day) budgets are enforced; user text is fenced as untrusted data.

### FR-4 Employer & job management
| ID | Requirement | Pri | Status |
| :--- | :--- | :---: | :---: |
| FR-4.1 | Company profile with admin verification before publishing | P0 | ✅ |
| FR-4.2 | Job CRUD with `DRAFT → PUBLISHED → CLOSED`, auto-expiry, filled event | P0 | ✅ |
| FR-4.3 | AI job-description generator + inclusive-language checker | P1 | ✅ |
| FR-4.4 | Team management with three workspace roles | P1 | ✅ |
| FR-4.5 | Plan quotas: active-job limit enforced on publish (`402` when exceeded) | P1 | ✅ |
| FR-4.6 | Plan quota for team seats (owner + members) enforced on invite (`402` when exceeded) | P1 | ✅ |
| FR-4.9 | Plan quota for monthly AI credits | P1 | ⬜ |
| FR-4.10 | Paid plans cannot be activated without payment in production (`BILLING_ALLOW_TEST_PLAN_UPGRADES=false`) | P1 | ✅ |
| FR-4.7 | Branded career page + verified reviews | P2 | ✅ |
| FR-4.8 | Signed outbound webhooks with delivery log, retries, SSRF-safe target validation | P1 | ✅ |

### FR-5 Applications & ATS pipeline
| ID | Requirement | Pri | Status |
| :--- | :--- | :---: | :---: |
| FR-5.1 | Apply with resume, answers and cover letter; one application per job per candidate | P0 | ✅ |
| FR-5.2 | State machine `APPLIED → SHORTLISTED → INTERVIEW → OFFER → HIRED`; `REJECTED` from any open stage; `WITHDRAWN` by candidate; illegal moves are rejected | P0 | ✅ |
| FR-5.3 | Full status history/timeline visible to the candidate | P0 | ✅ |
| FR-5.4 | Recruiter list/Kanban with filters, bulk actions, email templates; applicant email shown in the recruiter list | P1 | ✅ |
| FR-5.5 | Recruiter ↔ candidate messaging per application | P1 | ✅ |
| FR-5.6 | Rejection feedback to candidates | P2 | ✅ |
| FR-5.7 | Explainable match score (skill graph with `IMPLIES / RELATED_TO / PREREQUISITE_OF` edges) and AI applicant summary | P1 | ✅ |
| FR-5.8 | Talent pool tagging, re-engagement invites, outreach sequences | P2 | ✅ |

### FR-6 Assessment & interviewing
| ID | Requirement | Pri | Status |
| :--- | :--- | :---: | :---: |
| FR-6.1 | Job-level screening tests, assignment, candidate submission, auto-scoring | P1 | ✅ |
| FR-6.2 | Proctoring telemetry (tab switch, paste burst, copy, devtools) → integrity score; cross-candidate similarity | P2 | ✅ |
| FR-6.3 | Work-sample projects with a four-axis rubric and AI brief drafter | P2 | ✅ |
| FR-6.4 | Behavioural work-style assessment with interview probes | P2 | ✅ |
| FR-6.5 | Interview scheduling: propose slots, candidate confirms, ICS attachment, cancel/reschedule emails | P0 | ✅ |
| FR-6.6 | Live room: WebRTC signalling with one-time room ticket, shared code editor | P1 | ✅ |
| FR-6.7 | Local code runner (development): per-run temp directory, stripped environment, restricted-API guard, CPU/file/memory limits, 5 s timeout, output cap, rate limited. Disabled by default in production | P1 | ✅ |
| FR-6.8 | Run candidate code in an isolated environment: `remote` mode delegates to a Piston-compatible runner (separate container/service, no application secrets) | P1 | ✅ |
| FR-6.10 | Ship a ready-to-run isolated runner service in the Compose/Helm assets | P2 | ⬜ |
| FR-6.9 | Scorecards with hire recommendation; AI interview kit; transcript summary (`.vtt/.srt`) | P1 | ✅ |

### FR-7 Offers, references & onboarding
| ID | Requirement | Pri | Status |
| :--- | :--- | :---: | :---: |
| FR-7.1 | Create/send offer, PDF letter, candidate accept/decline; application → `HIRED` on accept | P0 | ✅ |
| FR-7.2 | Offer-acceptance predictor with what-if simulation (privacy-preserving signals) | P2 | ✅ |
| FR-7.3 | Passwordless reference checks (single-use expiring link) | P2 | ✅ |
| FR-7.4 | Post-hire onboarding plan, tasks with attachments and review status | P2 | ✅ |

### FR-8 Platform, admin & compliance
| ID | Requirement | Pri | Status |
| :--- | :--- | :---: | :---: |
| FR-8.1 | Admin: users, companies, jobs, reports, applications, audit & email logs, risk alerts, stats | P0 | ✅ |
| FR-8.2 | Runtime feature flags and maintenance banner (public config endpoint) | P1 | ✅ |
| FR-8.3 | In-app (SSE) + email notifications with per-category/channel preferences | P0 | ✅ |
| FR-8.4 | GDPR data export; spam guard | P1 | ✅ |
| FR-8.5 | Application events (`APPLICATION_SUBMITTED`, `APPLICATION_STATUS_CHANGED`) streamed to Kafka | P2 | ✅ |
| FR-8.6 | Pluggable file storage: local disk or PostgreSQL (`STORAGE_TYPE`) | P1 | ✅ |
| FR-8.7 | Erasure/retention workflows (DPDP/GDPR "delete my data") | P1 | ⬜ |
| FR-8.8 | Subscriptions with real payments (Razorpay/Stripe) | P1 | ⬜ |
| FR-8.9 | Metrics endpoint private by default (ADMIN role or scraper Basic credentials); security headers (HSTS, Referrer-Policy, nosniff, frame deny) | P1 | ✅ |
| FR-8.10 | Webhook targets validated against private ranges on create and at delivery; `https` required in production | P1 | ✅ |

---

## 5. Non-functional requirements

| Area | Requirement | Status |
| :--- | :--- | :---: |
| **Security** | OWASP ASVS L2 for auth/session; secrets only via environment/secret store; dependency scanning; security headers; operational endpoints restricted | 🚧 |
| **Privacy** | PII redaction before LLM calls; per-candidate AI consent flag; data export; retention policy | 🚧 |
| **Performance** | p95 < 300 ms reads, < 800 ms writes at 100 RPS on 2 vCPU; cached recommendations | benchmark pending |
| **Scalability** | Stateless API (needs object storage, scheduler locking, Redis fan-out for SSE) | 🚧 |
| **Reliability** | Graceful shutdown ✅; AI circuit breaker ✅; webhook retries ✅; transactional outbox ⬜ | 🚧 |
| **Observability** | Health probes, Prometheus metrics, Grafana dashboard, request-id logging ✅; alert rules and tracing ⬜ | 🚧 |
| **Accessibility / i18n** | WCAG 2.1 AA in the frontend; English now, Hindi/Punjabi planned | ⬜ |
| **Maintainability** | ≥ 70 % line coverage overall, ≥ 85 % on security packages; ADRs; Conventional Commits | 🚧 |
| **Compatibility** | Java 21, PostgreSQL 17, Redis 7, Kafka 3.9 | ✅ |

## 6. Key user journeys

1. **Candidate applies.** Sign up → verify email → upload resume (AI pre-fill) → search/recommendations → job detail with match breakdown → apply → timeline & notifications.
2. **Recruiter hires.** Register → create company → admin verifies → AI-drafted JD → publish → triage in Kanban (summary, match, integrity) → schedule interview → live room + scorecards → offer → onboarding.
3. **Admin moderates.** Review pending companies, handle job reports, audit actions, toggle a feature flag.
4. **Referee responds.** Opens emailed magic link → submits a structured reference → link is burned.

## 7. Release plan

| Release | Scope | Exit criteria |
| :--- | :--- | :--- |
| **R0 – Current** | FR-1…FR-8 core, deployed | Feature complete, demo-able |
| **R1 – Hardened pilot** | Bundled isolated runner, separate management port, AI-credit quotas, broader integration tests | ≥ 70 % coverage; load-test report |
| **R2 – Paid GA** | Payments, object storage, outbox + Kafka consumers, calendar sync, DPDP/GDPR erasure | 99.5 % SLO for 30 days |
| **R3 – Enterprise** | SSO/SCIM, public API keys, bias dashboard, audit export | Security review passed |

## 8. Risks & mitigations

| Risk | Impact | Mitigation |
| :--- | :--- | :--- |
| Running candidate code on the application host | High | Disabled by default in production; use `remote` mode with an isolated runner (FR-6.8) |
| AI hallucination affects hiring decisions | High | Validators, fallbacks, human-in-the-loop, no auto-reject |
| Algorithmic bias claims | High | Explainable scoring, bias dashboard, audit log of AI-assisted actions |
| Candidate PII leakage | High | Redaction, encryption at rest, retention policy, access logging |
| Vendor dependency (Gemini, email provider) | Medium | `AiClient` abstraction, fallbacks, dual email transports |
| Single-node file storage | Medium | PostgreSQL storage option now; object storage next |

## 9. Assumptions & open questions

- Currency/pricing is INR-first — which payment gateway (Razorpay vs Stripe)?
- Video: self-hosted TURN/SFU or a provider?
- Licence model (open source vs proprietary)?
- Compliance targets: GDPR, India DPDP Act, SOC 2?
- Frontend in this repository (monorepo) or separate?
