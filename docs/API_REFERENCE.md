# HireSphere — REST & SSE API Reference

All REST endpoints are prefixed with `/api/v1` and return the standard envelope:
```json
{
  "success": true,
  "message": "Human-readable status",
  "data": { },
  "timestamp": "2026-12-13T12:00:00Z"
}
```
Protected endpoints require `Authorization: Bearer <accessToken>` (HS256 JWT). Rate-limited endpoints return `HTTP 429 Too Many Requests` with `Retry-After` and `X-RateLimit-*` headers.

---

## 1. Authentication, TOTP 2FA & Stateless OAuth2

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/auth/register` | Public | Register Candidate or Recruiter account (`ADMIN` blocked) |
| `POST` | `/auth/login` | Public | Authenticate with email/password + Redis sliding-window rate limit (returns `mfaRequired` + `mfaChallengeToken` if 2FA is active) |
| `POST` | `/auth/mfa/verify-login` | Public | Verify Gate 2 TOTP 6-digit code or single-use backup code with `challengeToken` and issue JWT session |
| `GET` | `/auth/mfa/status` | Authenticated | Check 2FA status (`enabled`, `enabledAt`, `remainingBackupCodes`) |
| `POST` | `/auth/mfa/setup` | Authenticated | Generate encrypted TOTP secret and `otpauth://` URI for QR onboarding |
| `POST` | `/auth/mfa/enable` | Authenticated | Confirm first 6-digit TOTP code, activate 2FA, and return 8 one-time backup codes |
| `POST` | `/auth/mfa/disable` | Authenticated | Verify current password + valid TOTP/backup code and disable 2FA |
| `POST` | `/auth/mfa/backup-codes/regenerate` | Authenticated | Verify TOTP code and replace all 8 backup codes |
| `POST` | `/auth/refresh` | Public | Rotate refresh token family & issue new JWT |
| `POST` | `/auth/logout` | Public | Revoke current refresh token |
| `POST` | `/auth/logout-all` | Authenticated | Increment `tokenVersion` & invalidate all sessions |
| `GET` | `/auth/oauth/providers` | Public | List enabled social providers (`google`, `github`) |
| `GET` | `/auth/oauth/authorize/{provider}` | Public | Generate CSRF-protected OAuth2 authorization URL |
| `POST` | `/auth/oauth/exchange` | Public | Exchange OAuth code + state for JWT & auto-link email |

---

## 2. Public Job Board, Hybrid Semantic Search & Salary Insights

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/jobs` | Public | Paginated verified jobs with filters (skills, salary, work mode, sort) |
| `GET` | `/jobs/{id}` | Public | Full job detail with company verification status |
| `GET` | `/jobs/semantic-search` | Public | Hybrid vector (65% cosine) + keyword (35%) natural-language search |
| `GET` | `/public/salary-insights` | Public | Real-time PostgreSQL `P25`/`P50`/`P75` compensation percentiles & breakdowns (`q`, `location`, `workMode`, `minExp`, `maxExp`) |
| `GET` | `/public/platform-config` | Public | Active live feature flags & global announcement banner |
| `GET` | `/public/media/**` | Public | Serve uploaded user avatars and company logos |

---

## 3. Candidate Portal & AI Suite APIs (`ROLE_CANDIDATE`)

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` / `PUT` | `/candidates/me` | Read or update candidate profile, skills, experience, education, projects |
| `POST` | `/candidates/me/ai/parse-resume` | Parse uploaded PDF resume into structured profile sections (PII redacted, preview-only, rate-limited `AI`) |
| `POST` | `/candidates/me/ai/tailor-application` | Generate per-job cover letter, tailored headline, matched/missing ATS keywords & 3 bullet rewrites (rate-limited `AI`) |
| `GET` / `POST` / `DELETE` | `/candidates/me/ai/coach/messages` | Load, send (non-streaming), or clear persistent AI Career Coach chat history |
| `POST` | `/candidates/me/ai/coach/messages/stream` | Stream AI Career Coach reply token-by-token via SSE (`text/event-stream`, rate-limited `AI`) |
| `POST` | `/referrals/claim` | Claim a single-use `REF-XXXXXXXX` referral code (`INVITED → CLAIMED`) and return target job details |
| `GET` / `POST` / `DELETE` | `/candidates/me/github` (`/sync`) | Sync or disconnect GitHub engineering profile |
| `GET` / `POST` / `PATCH` / `DELETE` | `/candidate/job-alerts` (`/{id}/toggle`) | Manage saved job alerts (auto-triggered on job publish) |
| `GET` / `POST` | `/candidates/me/applications` | Submit job application & view status timeline |
| `GET` | `/candidate/applications/{id}/offer` | View formal digital offer letter |
| `POST` | `/candidate/applications/{id}/offer/accept` | Digitally sign & accept offer (auto-moves to `HIRED` + emails signed PDF) |
| `POST` | `/candidate/applications/{id}/offer/decline` | Decline offer with optional reason |
| `GET` | `/candidate/applications/{id}/offer/pdf` | Download server-generated Offer Letter PDF (Apache PDFBox) |
| `GET` | `/candidate/applications/{id}/rejection-insights` | Retrieve matched vs missing skills & recruiter note for rejected applications |
| `POST` | `/candidates/me/resume-ats/scan-profile` (`/scan-upload`) | AI ATS Resume Critic & score breakdown |
| `POST` / `GET` | `/candidates/me/mock-interviews/start` (`/{id}/turns/{n}/answer`) | 5-turn AI Mock Interview simulator & evaluation |
| `POST` / `GET` | `/candidates/me/assessments/start` (`/{id}/submit`) | Timed skill assessment quiz & Verified Badges |
| `GET` | `/users/me/export-data` | GDPR-compliant JSON export of all personal account data |

---

## 4. Recruiter, Hiring Team, Referrals & Webhooks APIs (`ROLE_RECRUITER`)

*Note: Mutating job, stage, offer, and bulk endpoints are restricted to `OWNER` and `HIRING_MANAGER` by `WorkspaceRbacInterceptor` (`INTERVIEWER` receives `403 Forbidden`).*

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` / `POST` / `PUT` | `/recruiter/company` | View workspace company; Owner-only create/update |
| `GET` / `POST` / `PATCH` / `DELETE` | `/recruiter/team` (`/invite`, `/accept-invite`, `/{id}/role`) | Multi-role hiring team management (`OWNER`, `HIRING_MANAGER`, `INTERVIEWER`) |
| `GET` / `POST` / `PATCH` | `/referrals/company`, `/referrals`, `/referrals/{id}/hire` | Create company-scoped referral invites (`REF-XXXXXXXX`), list company referrals, and mark hires as `HIRED` |
| `GET` / `POST` / `PATCH` / `DELETE` | `/recruiter/webhooks` (`/{id}/toggle`, `/{id}/test`, `/{id}/deliveries`, `/deliveries/{id}/retry`) | Manage HMAC-SHA256 signed outbound webhooks, send test `PING`, inspect delivery logs, and manually retry failed deliveries |
| `GET` / `POST` / `PUT` / `DELETE` | `/recruiter/jobs` (`/{id}/publish`, `/{id}/close`) | Full job lifecycle management (emits `JobPublishedEvent`) |
| `POST` | `/recruiter/ai/job-description` | AI Job Description Writer from structured brief |
| `POST` | `/recruiter/language-check` | Free, instant Inclusive Language & Bias Checker |
| `POST` | `/recruiter/applications/{id}/ai-summary` | Neutral AI Applicant 360° Summary |
| `POST` | `/recruiter/applications/{id}/interview-kit` | Private AI Interview Question Kit for interviewers |
| `PATCH` | `/recruiter/applications/{id}/status` | Move candidate ATS stage |
| `GET` / `POST` / `PUT` / `DELETE` | `/recruiter/applications/{id}/scorecards` | Multi-round structured interview scorecards & aggregate ratings |
| `GET` / `POST` | `/recruiter/applications/{id}/offer` (`/revoke`, `/pdf`) | Issue, revise, revoke, or download official Offer Letter PDF |
| `GET` / `POST` / `DELETE` | `/recruiter/bulk/templates` | Manage reusable company email templates |
| `POST` | `/recruiter/bulk/move-stage` & `/recruiter/bulk/send-email` | Atomic bulk stage updates & personalized template emails |
| `GET` / `POST` / `DELETE` | `/recruiter/talent-pool/{candidateId}` (`/tags`, `/invite`) | Talent Pool tagging & 1-click re-engagement job invites |
| `GET` | `/recruiter/analytics` | 14d/30d application trends & hiring conversion funnel |

---

## 5. Real-Time SSE, Messaging, Interviews & WebRTC Room

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` / `GET` | `/notifications/stream-ticket` & `/notifications/stream` | Issue one-time ticket & open real-time SSE notification stream |
| `GET` / `POST` | `/applications/{id}/messages` | Application-scoped Recruiter ↔ Candidate real-time chat |
| `POST` / `GET` | `/interviews/propose`, `/interviews/{id}/confirm`, `/interviews/{id}/ics` | Multi-slot interview scheduler & RFC 5545 `.ics` download |
| `POST` | `/recruiter/interviews/{id}/complete` | Mark interview `COMPLETED` and broadcast `room_ended` SSE event to close room |
| `POST` / `GET` | `/interview-rooms/{roomKey}/ticket`, `/{roomKey}/events`, `/{roomKey}/signal` | WebRTC P2P signaling & live collaborative code sync (supports numeric ID or `hs-xxxx-xxxx` room code) |
| `POST` | `/interview-rooms/execute-code` | Self-hosted sandboxed Java 21 & Python 3 code execution (5s timeout, rate-limited) |

---

## 6. Enterprise Admin APIs (`ROLE_ADMIN`)

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` / `PATCH` | `/admin/platform-flags` (`/{flagKey}`) | Toggle live platform feature flags & global announcement banner |
| `GET` | `/admin/compliance/spam-guard` | Scan for duplicate jobs, scam wording, and missing company domains |
| `GET` | `/admin/risk-alerts` & `/admin/system/redis-status` | Platform risk telemetry & live Redis Pub/Sub latency |
| `GET` / `POST` | `/admin/companies`, `/admin/jobs`, `/admin/users`, `/admin/ai`, `/admin/audit-logs` | Full platform verification, moderation, AI ops, and audit trails |