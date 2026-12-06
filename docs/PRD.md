# HireSphere — Product Requirements Document (PRD)

## 1. Executive Summary & Problem Statement

Modern technical hiring is fragmented across 5–7 disconnected tools: job boards for discovery, spreadsheets or legacy ATS for tracking, third-party platforms for online assessments, external video tools for interviews, static editors for offer letters, and zero feedback loops for rejected candidates.

**HireSphere** unifies the end-to-end hiring lifecycle into a single verified, AI-assisted platform serving three core ecosystems:
1. **Candidates** seeking transparent salaries, AI-powered interview preparation, verified skill credentials, and actionable feedback.
2. **Hiring Teams** (Owners, Hiring Managers, Technical Interviewers) needing structured screening, collaborative evaluation, live coding interviews, and compliant digital offers.
3. **Platform Administrators** requiring live feature governance, spam/fraud controls, AI budget resilience, and full auditability.

---

## 2. Target User Personas & Role Permissions

| Persona | System Role | Workspace Role | Primary Goals | Key Restrictions |
| :--- | :--- | :--- | :--- | :--- |
| **Job Seeker / Student** | `CANDIDATE` | N/A | Discover matching jobs, build ATS resumes, pass OAs & skill badges, prepare with AI Mock Interviews, sign digital offers | Cannot access recruiter pipelines or admin endpoints |
| **Company Owner / HR Lead** | `RECRUITER` | `OWNER` | Register & verify company, manage hiring team, publish jobs, evaluate candidates, extend formal offers | Company identity edits trigger admin re-verification |
| **Hiring Manager** | `RECRUITER` | `HIRING_MANAGER` | Publish jobs, triage pipeline, move stages, send bulk emails, extend offers, review scorecards | Cannot edit company profile or remove workspace Owner |
| **Technical Interviewer** | `RECRUITER` | `INTERVIEWER` | Review applicant profiles & GitHub snapshots, use AI Interview Kit, run live WebRTC + Code Pad interviews, submit Scorecards | Blocked (`403 Forbidden`) from posting/deleting jobs, moving stages, sending offers, or editing company settings |
| **Platform Admin** | `ADMIN` | N/A | Verify companies, moderate reported/spam jobs, toggle live feature flags, monitor Redis/AI health & audit trails | Cannot register via public signup or OAuth |

---

## 3. Core End-to-End User Journeys

### Journey A: Candidate Discovery to Signed Offer
1. **Onboarding:** Sign up via Email/Password or stateless Google/GitHub OAuth2; build profile, sync GitHub repositories, and earn Verified Skill Badges.
2. **Discovery:** Search verified jobs using Hybrid Semantic Search or save custom Job Alerts (`Java, Spring Boot · Remote · 10+ LPA`).
3. **Application & Screening:** Apply with resume; complete proctored Round 1 Screening OA (with tab-switch tracking and auto-shortlist on pass).
4. **Interviewing:** Confirm proposed interview slot (receives `.ics` calendar invite), practice using AI Prep & AI Mock Interview Room, and join the built-in WebRTC Video + Live Code Execution room.
5. **Offer & Closure:** Review official PDFBox Offer Letter (sent via Mailpit + In-App), digitally sign in-app → status automatically transitions to `HIRED` and both parties receive the signed PDF by email.
6. **Rejection Growth Loop:** If rejected, candidate receives structured Skill-Gap Insights (`matchedSkills`, `missingSkills`, recruiter note) with direct links to Mock Interviews and Skill Assessments.

### Journey B: Recruiter Triage to Collaborative Hire
1. **Job Authoring:** Draft job description via AI JD Writer; run free instant Inclusive Language & Bias Checker before publishing.
2. **Screening & Triage:** Filter across Kanban/List views (with optional Blind Screening), preview resumes inline without downloading, run atomic bulk stage transitions, and send personalized bulk emails using reusable company templates.
3. **Panel Evaluation:** Invite Hiring Managers and Technical Interviewers; collect structured multi-round Scorecards (`Strong Hire / Hire / Lean No / No Hire`) with auto-aggregated averages.
4. **Re-Engagement:** Tag strong runner-up candidates (`Silver Medalist`, `Strong Backend`) in the company Talent Pool and send 1-click direct invitations for future published roles.

### Journey C: Admin Trust, Safety & Live Ops
1. **Verification & Moderation:** Review pending company verifications, resolve candidate job reports, and run automated Spam & Duplicate Job Guard scans.
2. **Live Governance:** Toggle AI features or broadcast a real-time Global Announcement Banner via Live Feature Flags without restarting backend containers.
3. **Compliance:** Monitor audit logs, email delivery logs, Redis Pub/Sub latency, and support user-initiated GDPR JSON data exports.

---

## 4. Non-Functional Requirements (NFRs)

- **Security & Authentication:** Stateless HS256 JWT access tokens with `tokenVersion` revocation (`logoutAll`), rotating refresh token families, BCrypt password hashing, login brute-force throttling, and Redis-backed one-time OAuth2 CSRF state tokens.
- **Role-Based Access Control (RBAC):** Method-level `@PreAuthorize` combined with `WorkspaceRbacInterceptor` enforcing fine-grained company permissions (`OWNER` vs `HIRING_MANAGER` vs `INTERVIEWER`).
- **Privacy & Zero-PII AI:** Resume text passes through `PiiRedactor` before any LLM call; candidate AI review respects opt-in `candidate_ai_settings`; withdrawn applications immediately restrict employer resume access.
- **Resilience & Graceful Degradation:** All Gemini AI calls pass through `ResilientAiClient` (circuit breaker, bulkhead concurrency cap, retry policy, token quota enforcement, and Caffeine caching) with deterministic template fallbacks when AI is unavailable.
- **Real-Time Responsiveness:** Server-Sent Events (SSE) with Redis Pub/Sub cluster fan-out deliver instant UI updates across notifications, chat messages, stage transitions, and offer acceptances without page reloads.
- **Code Execution Safety:** JavaScript runs in browser Web Workers (3s timeout); Java 21 and Python 3 execute in isolated temporary directories inside the container with a strict 5-second kill timeout and 16KB output cap.
