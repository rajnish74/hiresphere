# HireSphere — Product Requirements Document (PRD)

| Field | Value |
| :--- | :--- |
| **Product** | HireSphere (AI-Powered Hiring, Screening & Live Interviewing Platform) |
| **Status** | Phase 1 Complete (Modular Monolith · Flyway `V1`–`V37`) |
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
- Maintain clean modular domain boundaries so high-load subsystems can be extracted into Microservices without rewriting business logic.

### Non-Goals (Intentional Scope Boundaries)
- **Not a Social Network:** No LinkedIn-style social feed, likes, or follower graph — keeps focus strictly on hiring velocity.
- **Not an HRIS / Payroll System:** ATS scope cleanly concludes at digitally signed Offer Acceptance (`HIRED`); post-joining payroll/PF/leave management is intentionally out of scope.
- **No Unverified Job Scraping:** Only verified employer organizations (`APPROVED`) can publish live openings.

---

## 3. Personas & Role-Based Access Matrix

| Capability | `CANDIDATE` | `OWNER` | `HIRING_MANAGER` | `INTERVIEWER` | `ADMIN` |
| :--- | :---: | :---: | :---: | :---: | :---: |
| Browse / Semantic Search / Apply / Job Alerts | Yes | Public Read | Public Read | Public Read | Public Read |
| AI Mock Interview / Resume Studio / Skill Badges | Yes | No | No | No | No |
| Edit Company Profile & Manage Hiring Team | No | Yes | No (`403`) | No (`403`) | Moderate |
| Create / Publish / Close / Delete Jobs | No | Yes | Yes | No (`403`) | Moderate |
| Move Pipeline Stages / Bulk Actions / Send Offers | No | Yes | Yes | No (`403`) | Read-Only |
| View Candidates / AI Kit / Video Room / Scorecards | Own Only | Yes | Yes | Yes | Read-Only |
| Feature Flags / Spam Guard / Company Verification | No | No | No | No | Yes |

---

## 4. Functional Requirements & Acceptance Criteria

### FR-1: Identity, Stateless OAuth2 & Security
- Users can register/login with Email/Password or Google/GitHub OAuth2.
- OAuth2 uses single-use Redis CSRF `state` tokens (5-min TTL) and server-side `POST /auth/oauth/exchange`; existing verified emails auto-link without duplicate accounts.
- `ADMIN` registration is strictly blocked on public signup and OAuth flows.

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
- Confirmed interviews generate authorized one-time room tickets (`@Transactional(readOnly = true)`) enforcing participant checks, cancellation blocks, and `endsAt + 30m` expiry.
- Peer-to-peer WebRTC supports audio/video, screen share, and synced Live Code Pad.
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

---

## 5. Edge Cases & Security Guardrails

| Scenario | Enforced System Behavior |
| :--- | :--- |
| Candidate withdraws application | Employer resume download/preview immediately disabled; OA assignment blocked |
| Company edits legal name or website after `APPROVED` | Anti-fraud rule automatically resets company to `PENDING` for admin re-verification |
| `INTERVIEWER` attempts stage move, job delete, or offer send | `WorkspaceRbacInterceptor` returns `403 Forbidden`; UI hides restricted controls |
| Gemini API outage or quota exhaustion | Circuit breaker opens; deterministic template/trigram fallback keeps core hiring 100% functional |
| Duplicate OAuth callback in React 19 StrictMode | `useRef` guard ensures one-time authorization code is exchanged exactly once |

---

## 6. Success Metrics (KPIs)

- **Hiring Velocity:** Median time from `APPLIED` → `SHORTLISTED` and `INTERVIEW` → `HIRED`.
- **Offer Conversion:** Percentage of digital offers accepted before expiry.
- **Screening Quality:** Round 1 OA completion rate and proctoring integrity (`tabSwitchCount == 0`).
- **System Reliability:** API p95 latency (`< 250ms` non-AI), SSE delivery latency (`< 200ms`), and AI cache hit rate.