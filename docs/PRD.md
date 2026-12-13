# HireSphere — Product Requirements Document (PRD)

| Field | Value |
| :--- | :--- |
| **Product** | HireSphere (AI-Powered Hiring, Screening & Live Interviewing Platform) |
| **Status** | Phase 1 + Track 1 + Track 2 Complete (Modular Monolith · Flyway `V1`–`V42`) |
| **Target Users** | Tech Candidates, Startups & Hiring Teams, Platform Administrators |
| **Architecture** | Spring Boot 4.1.2 (Java 21) · PostgreSQL 17 · Redis 7 · React 19 · TypeScript |

---

## 1. Problem Statement

Technical hiring today is broken across two sides:
- **For Hiring Teams:** Recruiters switch between 5–7 disconnected tools (job portals, spreadsheets, HackerRank/Codility, Zoom, Google Docs/DocuSign), leading to slow triage, inconsistent interview feedback, and biased or unstructured hiring decisions.
- **For Candidates:** Applicants face opaque salaries, zero visibility into application status, unverified skill claims, and cold automated rejections with no actionable skill-gap feedback.

**HireSphere** solves this by unifying job discovery, verified skill screening, collaborative panel evaluation, live coding interviews, and legally structured digital offers into one real-time platform.

---

## 2. Goals & Explicit Non-Goals

### Goals
- Provide an end-to-end hiring workflow from Job Publishing → Screening OA → Live Video + Code Interview → Scorecard → Digitally Signed Offer (`HIRED`).
- Deliver high-signal, privacy-preserving AI assistance (zero PII sent to LLMs, deterministic fallbacks when AI is degraded).
- Support multi-role company collaboration (`OWNER`, `HIRING_MANAGER`, `INTERVIEWER`) with strict backend + UI RBAC.
- Enforce production security guardrails (distributed Redis rate limiting, RFC 6238 TOTP 2FA/MFA, and HMAC-SHA256 signed outbound webhooks).
- Maintain clean modular domain boundaries so high-load subsystems can be extracted into Microservices without rewriting business logic.

### Non-Goals (Intentional Scope Boundaries)
- **Not a Social Network:** No LinkedIn-style social feed, likes, or follower graph — keeps focus strictly on hiring velocity.
- **Not an HRIS / Payroll System:** ATS scope cleanly concludes at digitally signed Offer Acceptance (`HIRED`); post-joining payroll/PF/leave management is intentionally out of scope (external HRMS tools integrate via Outbound Webhooks).
- **No Unverified Job Scraping:** Only verified employer organizations (`APPROVED`) can publish live openings.

---

## 3. Personas & Role-Based Access Matrix

| Capability | `CANDIDATE` | `OWNER` | `HIRING_MANAGER` | `INTERVIEWER` | `ADMIN` |
| :--- | :---: | :---: | :---: | :---: | :---: |
| Browse / Semantic Search / Salary Insights / Apply / Job Alerts | Yes | Public Read | Public Read | Public Read | Public Read |
| AI Resume Auto-Fill / Cover Letter Tailor / Streaming Career Coach | Yes | No | No | No | No |
| AI Mock Interview / Resume Studio / Skill Badges | Yes | No | No | No | No |
| Claim Official Referral Code (`REF-XXXXXXXX`) | Yes | No | No | No | No |
| Opt-in TOTP 2FA & Recovery Backup Codes | Yes | Yes | Yes | Yes | Yes |
| Edit Company Profile, Webhooks, Referrals & Manage Hiring Team | No | Yes | No (`403`) | No (`403`) | Moderate |
| Create / Publish / Close / Delete Jobs | No | Yes | Yes | No (`403`) | Moderate |
| Move Pipeline Stages / Bulk Actions / Send Offers | No | Yes | Yes | No (`403`) | Read-Only |
| View Candidates / AI Kit / Video Room / Scorecards | Own Only | Yes | Yes | Yes | Read-Only |
| Feature Flags / Spam Guard / Company Verification | No | No | No | No | Yes |

---

## 4. Functional Requirements & Acceptance Criteria

### FR-1: Identity, Stateless OAuth2, TOTP 2FA & Rate Limiting
- Users can register/login with Email/Password or Google/GitHub OAuth2.
- OAuth2 uses single-use Redis CSRF `state` tokens (5-min TTL) and server-side `POST /auth/oauth/exchange`; existing verified emails auto-link without duplicate accounts.
- `ADMIN` registration is strictly blocked on public signup and OAuth flows.
- Any user can opt in to **TOTP 2FA (RFC 6238)** via QR code (Google Authenticator / Authy), receiving 8 single-use recovery backup codes; login enforces a two-step Redis challenge token before issuing JWTs.
- Sensitive endpoints (login, AI extraction, code execution, write mutations) are protected by **Distributed Redis Sliding-Window Rate Limiting** returning `HTTP 429` with `Retry-After` headers.

### FR-2: Discovery, Hybrid Semantic Search & Saved Job Alerts
- Public job board supports server-side pagination (`10/page`), work mode, salary bands, and Hybrid Semantic Search (65% Gemini cosine similarity + 35% keyword score, filtered at `>= 40%` relevance).
- Candidates can save up to 10 Job Alerts; publishing a matching job triggers `JobPublishedEvent` → deduplicated In-App Notification + HTML email.

### FR-3: Recruiter AI Co-Pilot & Inclusive Language Guard
- Recruiters can draft structured JDs from role title, seniority, skills, and highlights (`POST /recruiter/ai/job-description`).
- Free, instant rule-based Inclusive Language Checker (`POST /recruiter/language-check`) flags gender, age, marital status, appearance, and disability bias with severity ratings and remediation advice.
- Recruiters can generate a neutral, fact-based AI Applicant Summary and a private AI Interview Question Kit (never exposed to candidates).

### FR-4: Proctored Round 1 Screening OA & Verified Skill Badges
- Recruiters configure per-job MCQ tests (with optional AI +5 question drafting and auto-shortlist on pass).
- Assignment is strictly gated to `APPLIED` and `SHORTLISTED` stages (blocked on `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`).
- Browser `visibilitychange` tracks tab switches; server grades answers without exposing `correctOption` while `IN_PROGRESS`.

### FR-5: Live WebRTC Video Room & Self-Hosted Code Execution
- Confirmed interviews generate unique shareable room codes (`hs-xxxx-xxxx`) and authorized one-time room tickets (`@Transactional(readOnly = true)`) enforcing participant checks, cancellation/completion blocks, and `endsAt + 30m` expiry.
- Peer-to-peer WebRTC supports audio/video, screen share (with automatic camera restore on share end), room completion broadcast (`room_ended`), and synced Live Code Pad.
- Code executes safely: JavaScript in browser Web Workers (3s timeout); Java 21 & Python 3 in isolated container temp directories (5s timeout, `-Xmx128m`, 16KB output cap).

### FR-6: Structured Multi-Round Scorecards
- Interviewers/Recruiters submit round-wise 1–5 ratings across Technical Depth, Problem Solving, Communication, and Culture Fit plus `STRONG_HIRE` / `HIRE` / `LEAN_NO` / `NO_HIRE` verdicts.
- System auto-aggregates average score and verdict counts per application.

### FR-7: Digital Offer Letters, PDFBox & Candidate E-Sign
- Recruiters extend/revise formal digital offers (CTC, joining date, location, expiry, terms).
- Backend generates a formal A4 Offer Letter PDF via Apache PDFBox 3.0.8 and emails it as an attachment.
- Candidate digital signature atomically transitions application `OFFER` → `HIRED`, updates the PDF with signature + IST timestamp, and emails the signed copy to both Candidate and Recruiter.

### FR-8: Rejection Skill-Gap Insights & Talent Pool Re-Engagement
- Rejected candidates view matched vs. missing skills, non-system recruiter feedback notes, and direct links to Mock Interviews and Skill Assessments.
- Recruiters tag runner-up candidates (`Silver Medalist`, `Strong Backend`) and send 1-click re-engagement invites to other published jobs (blocked if candidate already applied to the target job).

### FR-9: Admin Governance, Live Feature Flags & GDPR Compliance
- Admins toggle AI modules and broadcast a live Global Announcement Banner via PostgreSQL-backed flags with zero restarts.
- Automated Spam Guard detects duplicate openings, scam wording (`registration fee`, `pay to apply`), and missing corporate domains.
- Any authenticated user can download a complete personal data archive (`hiresphere-my-data.json`) excluding password hashes.

### FR-10: Signed Outbound Employer Webhooks
- Company owners register external HTTPS webhook URLs and subscribe to hiring lifecycle events (`APPLICATION_SUBMITTED`, `APPLICATION_STAGE_CHANGED`, `INTERVIEW_SCHEDULED`, `OFFER_SENT`, `OFFER_ACCEPTED`, `OFFER_DECLINED`).
- Every delivery is signed with `HMAC-SHA256` (`X-HireSphere-Signature: t=<epoch>,v1=<hex>`), guarded against SSRF targets, retried with exponential backoff (`1m → 5m → 15m`), and inspectable via live Delivery Logs, Test Ping, and 1-click manual retry.

### FR-11: 1-Click AI Resume Parser & Idempotent Profile Auto-Fill
- Candidates parse their uploaded PDF resume (`POST /candidates/me/ai/parse-resume`) into Basic Info, Skills, Experience, Education, and Projects with PII redaction before Gemini calls.
- Nothing is saved until the candidate reviews checkboxes and clicks **Apply Selected to Profile**; normalized composite-key deduplication skips existing entries so re-applying after resume updates never creates duplicates.

### FR-12: Per-Job AI Cover Letter & Resume Tailoring
- Inside Step 2 (`Resume & note`) of the Apply Wizard, candidates choose a tone (`PROFESSIONAL`, `CONCISE`, `ENTHUSIASTIC`) and generate a grounded cover letter, tailored headline, matched vs. missing ATS keywords, and 3 copyable resume bullet rewrites.
- Clicking **Insert Cover Letter** populates the application message box saved to `applications.cover_letter` and displayed cleanly to the recruiter.

### FR-13: Real-Time SSE Streaming AI Career Coach
- Profile-aware multi-turn career mentor (`/career-coach`) that loads the candidate's real skills, experience, education, and projects alongside a 10-turn sliding memory window persisted in PostgreSQL (`V41`).
- Streams replies token-by-token over Server-Sent Events (`POST /candidates/me/ai/coach/messages/stream`) using Java 21 Virtual Threads and renders clean Markdown (headings, bold, bullets, inline code).

### FR-14: Live Salary Insights & Market Compensation Explorer
- Public explorer (`/salary-insights`) powered by PostgreSQL `PERCENTILE_CONT` computing `P25`, `Median (P50)`, `P75`, and `Min–Max` across published jobs with disclosed pay.
- Filterable by Role keyword, City, Work Mode (`REMOTE` / `HYBRID` / `ONSITE`), and Experience band (`0–1`, `2–4`, `5+ yrs`), with breakdowns by Experience, Work Mode, Top Cities, Top-Paying Skills, and an interactive CTC benchmark input.

### FR-15: Enterprise Company-Scoped Referral System
- Recruiters generate single-use `REF-XXXXXXXX` referral invite links strictly for their own company's published roles (`V42`) with a recommendation note.
- Candidates cannot forge referrals; they enter or open a received `REF-XXXXXXXX` link on `/referrals` to claim (`INVITED → CLAIMED`) and jump straight to applying.
- Recruiters track all company referrals on `/recruiter/referrals` and mark successful hires as `HIRED`.

---

## 5. Edge Cases & Security Guardrails

| Scenario | Enforced System Behavior |
| :--- | :--- |
| Candidate withdraws application | Employer resume download/preview immediately disabled; OA assignment blocked |
| Company edits legal name or website after `APPROVED` | Anti-fraud rule automatically resets company to `PENDING` for admin re-verification |
| `INTERVIEWER` attempts stage move, job delete, or offer send | `WorkspaceRbacInterceptor` returns `403 Forbidden`; UI hides restricted controls |
| Brute-force login or AI/sandbox quota spam | Atomic Redis Lua sliding-window limiter returns `429 Too Many Requests` + `Retry-After` before hitting DB/BCrypt |
| Replayed TOTP code within the same 30s window | `last_used_step` check rejects any code at or below the previously verified time step |
| Webhook URL targets `localhost`, `127.0.0.1`, or `169.254.*` | SSRF validator rejects endpoint registration with `400 Bad Request` |
| Gemini API outage or quota exhaustion | Circuit breaker opens; deterministic template/trigram fallback keeps core hiring 100% functional |
| Duplicate OAuth callback in React 19 StrictMode | `useRef` guard ensures one-time authorization code is exchanged exactly once |
| Candidate attempts to create a referral or recruiter targets another company's job | `POST /api/v1/referrals` enforces `ROLE_RECRUITER`/`ROLE_ADMIN` + `findByIdAndCompanyId`; self-referrals, self-claims, and duplicate `(referrer, job, email)` rows are rejected |
| Candidate re-runs AI Resume Auto-Fill after updating their PDF | Normalized composite-key deduplication skips existing experience, education, project, and skill entries while saving only new items |

---

## 6. Success Metrics (KPIs)

- **Hiring Velocity:** Median time from `APPLIED` → `SHORTLISTED` and `INTERVIEW` → `HIRED`.
- **Offer Conversion:** Percentage of digital offers accepted before expiry.
- **Screening Quality:** Round 1 OA completion rate and proctoring integrity (`tabSwitchCount == 0`).
- **System Reliability:** API p95 latency (`< 250ms` non-AI), SSE delivery latency (`< 200ms`), webhook delivery success rate, and AI cache hit rate.