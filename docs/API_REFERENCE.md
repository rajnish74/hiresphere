# HireSphere — API Reference

> **Version:** 0.0.1-SNAPSHOT · **Base URL (local):** `http://localhost:8082` · **Prefix:** `/api/v1`
> **Endpoints documented:** 281 (generated from controller source — see §3)
> **Interactive docs:** Swagger UI at `/swagger-ui.html` and OpenAPI JSON at `/v3/api-docs` (enabled in `dev`; set `SWAGGER_ENABLED=true` to enable elsewhere)

---

## 1. Conventions

### 1.1 Authentication
Protected endpoints require a Bearer JWT (HS256, issuer `hiresphere`):

```http
Authorization: Bearer <accessToken>
```

| Token | Lifetime | Notes |
| :--- | :--- | :--- |
| Access token | 15 min | Claims: `sub` (user id), `email`, `role` (`CANDIDATE` / `RECRUITER` / `ADMIN`), `ver` (token version) |
| Refresh token | 7 days | Rotated on every `POST /auth/refresh`; revoked on logout |
| Token version | — | `POST /auth/logout-all`, password change or account block increments `ver`; older access tokens are rejected |

**Two-factor login.** If TOTP is enabled, `POST /auth/login` responds with `mfaRequired: true` and a challenge token; finish with `POST /auth/mfa/verify-login`.

### 1.2 Success envelope
```json
{
  "success": true,
  "message": "Success",
  "data": { },
  "timestamp": "2026-12-19T10:15:30Z"
}
```

### 1.3 Pagination
Standard Spring `Pageable` query parameters: `page` (0-based), `size`, `sort=field,asc|desc`. Paginated `data`:
```json
{ "content": [], "page": 0, "size": 10, "totalElements": 0, "totalPages": 0 }
```

### 1.4 Error envelope
```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/v1/auth/register",
  "fieldErrors": { "email": "must be a well-formed email address" },
  "requestId": "b6f1c1e2-…",
  "timestamp": "2026-12-19T10:15:30Z"
}
```
Each request is tagged via the `X-Request-Id` header (also the log MDC key `requestId`). Quote it when reporting issues.

| Status | Meaning |
| :--- | :--- |
| `400` | Validation failure or business-rule violation |
| `401` | Missing, expired or revoked token |
| `402` | Plan limit reached (active jobs, team seats) or a paid plan requested while payments are not enabled |
| `403` | Authenticated but not permitted (role / workspace role / not your company) |
| `404` | Not found (also used to avoid leaking resources across tenants) |
| `409` | Duplicate resource or illegal state transition |
| `429` | Rate limit exceeded (see §1.5) |

### 1.5 Rate limiting
Endpoints annotated with a rate-limit policy are limited per 60-second sliding window, backed by Redis:

| Policy | Limit | Keyed by | Applied to |
| :--- | :--- | :--- | :--- |
| `AUTH` | 10 requests | client IP | `register`, `login`, `forgot-password`, `reset-password`, `resend-verification`, `mfa/verify-login` |
| `AI` | 100 requests | user | AI generation endpoints |
| `CODE_EXEC` | 10 requests | user | `POST /interview-rooms/execute-code` |
| `WRITE` | 30 requests | user | selected write endpoints |

Responses include `X-RateLimit-Limit` and `X-RateLimit-Remaining`; a blocked request returns `429` with `Retry-After` (seconds). Limits are shared across instances when Redis is available; if Redis is not configured or temporarily unreachable, each instance enforces the same limits in memory. The client address is the socket/container-resolved address (`X-Forwarded-For` is only honoured for a configured number of trusted proxy hops). AI endpoints additionally apply per-user quotas (10 calls/min, 50 000 tokens/day; 1 000 000 tokens/day globally) — see `GET /ai/quota`.

### 1.6 Server-Sent Events
`EventSource` cannot set an `Authorization` header, so streams use one-time tickets:

1. `POST /notifications/stream-ticket` (authenticated) → short-lived single-use ticket.
2. `GET /notifications/stream?ticket=<ticket>` → `text/event-stream`.

The AI Career Coach streams tokens from `POST /candidates/me/ai/coach/messages/stream`. Interview-room signalling uses `GET /interview-rooms/{roomKey}/events` after obtaining a room ticket from `POST /interview-rooms/{roomKey}/ticket`.

### 1.7 Outbound webhooks
Recruiters register endpoints under `/recruiter/webhooks`. Target URLs must be `http(s)` (`https` only when `WEBHOOK_REQUIRE_HTTPS=true`, the production default), must not embed credentials, and must resolve to public addresses (loopback, link-local, private, multicast, carrier-grade NAT and unique-local ranges are rejected). The same check runs when the endpoint is created and again at delivery time; HTTP redirects are not followed.

Each delivery is a `POST` with:

| Header | Value |
| :--- | :--- |
| `Content-Type` | `application/json` |
| `User-Agent` | `HireSphere-Webhooks/1.0` |
| `X-HireSphere-Event` | Event type |
| `X-HireSphere-Delivery` | Delivery id |
| `X-HireSphere-Signature` | `t=<unix-seconds>,v1=<hex HMAC-SHA256>` |

Signature = `HMAC_SHA256(secret, "<t>." + rawBody)` using the `whsec_…` secret shown at creation. Verify with a constant-time comparison and reject timestamps older than ~5 minutes. Failed deliveries retry after **1, 5 and 15 minutes**; retry manually with `POST /recruiter/webhooks/deliveries/{deliveryId}/retry`.

Event types: `APPLICATION_SUBMITTED`, `APPLICATION_STAGE_CHANGED`, `INTERVIEW_SCHEDULED`, `OFFER_SENT`, `OFFER_ACCEPTED`, `OFFER_DECLINED`, `PING`.

### 1.8 Code execution
`POST /interview-rooms/execute-code` runs Java or Python snippets for live interviews. Behaviour depends on `CODE_RUNNER_MODE`: `disabled` (production default — the endpoint answers `400 Code execution is disabled on this server.`), `local` (restricted child process, development only) or `remote` (an isolated Piston-compatible runner at `CODE_RUNNER_REMOTE_URL`). Requests are limited to 15 000 characters of code and 2 000 of stdin, 5 s of run time and 16 KB of output, and are rate limited (`CODE_EXEC`).

### 1.9 Domain state machines
- **Application** — `APPLIED → SHORTLISTED → INTERVIEW → OFFER → HIRED`; `REJECTED` from any open stage; `WITHDRAWN` (candidate only). `HIRED`, `REJECTED`, `WITHDRAWN` are terminal.
- **Job** — `DRAFT → PUBLISHED → CLOSED`. Publishing is subject to the company's active-job quota and inviting team members to the seat quota (`402` when exceeded).
- **Workspace roles** (per company) — `OWNER`, `HIRING_MANAGER`, `INTERVIEWER`, layered on the global `RECRUITER` role.

### 1.10 Access legend
`Public` = no token · `Authenticated` = any valid token (further checks in the service layer) · `CANDIDATE` / `RECRUITER` / `ADMIN` = role-gated. Recruiter endpoints are additionally restricted by workspace role and company ownership.

---

## 2. Endpoint catalogue


### 2.1 Authentication, MFA & OAuth — `/api/v1/auth` (19)


**OAuthController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/auth/oauth/authorize/{provider}` | Public | — | Authorize |
| `POST` | `/auth/oauth/exchange` | Public | — | Exchange |
| `GET` | `/auth/oauth/providers` | Public | — | Providers |

**MfaController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/auth/mfa/backup-codes/regenerate` | Authenticated | — | Regenerate |
| `POST` | `/auth/mfa/disable` | Authenticated | — | Disable |
| `POST` | `/auth/mfa/enable` | Authenticated | — | Enable |
| `POST` | `/auth/mfa/setup` | Authenticated | — | Setup |
| `GET` | `/auth/mfa/status` | Authenticated | — | Status |
| `POST` | `/auth/mfa/verify-login` | Public | AUTH | Verify login |

**AuthController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/auth/change-password` | Authenticated | — | Change password |
| `POST` | `/auth/forgot-password` | Public | AUTH | Forgot password |
| `POST` | `/auth/login` | Public | AUTH | Login |
| `POST` | `/auth/logout` | Public | — | Logout |
| `POST` | `/auth/logout-all` | Authenticated | — | Logout all |
| `POST` | `/auth/refresh` | Public | — | Refresh |
| `POST` | `/auth/register` | Public | AUTH | Register |
| `POST` | `/auth/resend-verification` | Authenticated | AUTH | Resend verification |
| `POST` | `/auth/reset-password` | Public | AUTH | Reset password |
| `POST` | `/auth/verify-email` | Public | — | Verify email |

### 2.2 Users — `/api/v1/users` (5)


**UserController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/users/me` | Authenticated | — | Me |
| `PUT` | `/users/me` | Authenticated | — | Update me |

**NotificationPreferenceController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/users/me/notification-preferences` | Authenticated | — | Get |
| `PUT` | `/users/me/notification-preferences` | Authenticated | — | Update |

**ComplianceController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/users/me/export-data` | Authenticated | — | Export my data |

### 2.3 Public APIs — `/api/v1/public` (14)


**PlatformFlagController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/public/platform-config` | Public | — | Public config |

**SalaryInsightsController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/public/salary-insights` | Public | — | Get P25/Median/P75 salary percentiles and breakdowns |

**PublicCompanyController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/public/companies/{id}` | Public | — | Get |

**LandingController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/public/popular-skills` | Public | — | Popular skills |
| `GET` | `/public/stats` | Public | — | Stats |
| `GET` | `/public/top-companies` | Public | — | Top companies |

**PublicCareerPageController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/public/careers/company/{companyId}/slug` | Public | — | Get slug by company |
| `GET` | `/public/careers/{slug}` | Public | — | Get by slug |

**MediaController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/public/media/avatar/{userId}` | Public | — | Serve user profile photo |
| `GET` | `/public/media/company-logo/{companyId}` | Public | — | Serve company logo |

**PublicReferenceController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/public/references/{token}` | Public | — | Load public reference check form metadata by secure token |
| `POST` | `/public/references/{token}` | Public | — | Submit structured reference feedback (locks token as single-use) |

**PublicCandidateController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/public/candidates/{userId}` | Public | — | View |

**SkillGraphController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/public/skill-graph/explore` | Public | — | Explore canonical skill ontology and weighted edges |

### 2.4 Public Jobs — `/api/v1/jobs` (6)


**JobReportController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/jobs/{jobId}/reports` | CANDIDATE | — | Report |

**PublicJobController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/jobs` | Public | — | Search jobs |
| `GET` | `/jobs/facets` | Public | — | Filter counts |
| `GET` | `/jobs/{id}` | Public | — | Get |

**SemanticSearchController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/jobs/semantic-search` | Public | — | Hybrid semantic + keyword job search using Gemini vector embeddings |

**CandidateApplicationController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/jobs/{jobId}/applications` | CANDIDATE | — | Apply |

### 2.5 Candidate Portal — `/api/v1/candidates` (67)


**CandidateMockInterviewController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/mock-interviews` | CANDIDATE | — | List candidate's past mock interview sessions |
| `POST` | `/candidates/me/mock-interviews/start` | CANDIDATE | — | Start a new 5-question AI mock interview session |
| `GET` | `/candidates/me/mock-interviews/{sessionId}` | CANDIDATE | — | Get a specific mock interview session with all turns and feedback |
| `GET` | `/candidates/me/mock-interviews/{sessionId}/delivery-analytics` | CANDIDATE | — | Get speech delivery, filler-word, hedging & conciseness analytics for a mock session |
| `POST` | `/candidates/me/mock-interviews/{sessionId}/turns/{turnNumber}/answer` | CANDIDATE | — | Submit an answer for a question and get instant AI scoring & feedback |

**CareerCoachController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `DELETE` | `/candidates/me/ai/coach/messages` | CANDIDATE | — | Clear career coach conversation history |
| `GET` | `/candidates/me/ai/coach/messages` | CANDIDATE | — | Load recent career coach chat history |
| `POST` | `/candidates/me/ai/coach/messages` | CANDIDATE | AI | Send a message to the AI Career Coach |
| `POST` | `/candidates/me/ai/coach/messages/stream` | CANDIDATE | AI | Stream a reply from the AI Career Coach via SSE |

**CandidateResumeAiController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/candidates/me/ai/parse-resume` | CANDIDATE | AI | Parse uploaded resume into profile fields |
| `POST` | `/candidates/me/ai/resume-skills` | CANDIDATE | — | Suggest skills from my uploaded resume |
| `POST` | `/candidates/me/ai/tailor-application` | CANDIDATE | AI | Generate tailored cover letter & resume suggestions for a job |

**ProctoringController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/candidates/me/screening/{assignmentId}/telemetry` | CANDIDATE | — | Record a candidate proctoring event or submission fingerprint |

**ScreeningController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/applications/{applicationId}/screening` | CANDIDATE | — | View assigned Round 1 screening test for my application (Candidate) |
| `POST` | `/candidates/me/screening/{assignmentId}/submit` | CANDIDATE | — | Submit Round 1 screening test answers with tab-switch proctoring count (Candidate) |

**CandidateJobReportController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/job-reports` | CANDIDATE | — | Mine |

**SkillAssessmentController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/assessments` | CANDIDATE | — | List candidate's past assessment attempts |
| `POST` | `/candidates/me/assessments/start` | CANDIDATE | — | Start a 5-minute timed skill/aptitude assessment |
| `POST` | `/candidates/me/assessments/{assessmentId}/submit` | CANDIDATE | — | Submit assessment answers for server-side grading |
| `GET` | `/candidates/{candidateUserId}/verified-badges` | ADMIN / RECRUITER / CANDIDATE | — | Get verified skill badges for a candidate (visible to candidate & recruiters) |

**CandidateJobFlagsController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/job-flags` | CANDIDATE | — | Flags |

**CandidateDashboardController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/dashboard` | CANDIDATE | — | Dashboard |

**CandidateProfileViewController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/profile-views` | CANDIDATE | — | Summary |

**CandidateApplicationController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/applications` | CANDIDATE | — | List |
| `GET` | `/candidates/me/applications/counts` | CANDIDATE | — | Counts |
| `GET` | `/candidates/me/applications/{id}` | CANDIDATE | — | Get |
| `POST` | `/candidates/me/applications/{id}/withdraw` | CANDIDATE | — | Withdraw |
| `GET` | `/candidates/me/apply-prefill` | CANDIDATE | — | Prefill |

**JobMatchController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/job-matches/{jobId}` | CANDIDATE | — | Match |

**CandidateResumeAtsController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/candidates/me/resume-ats/scan-profile` | CANDIDATE | — | Scan candidate's saved profile PDF resume |
| `POST` | `/candidates/me/resume-ats/scan-upload` | CANDIDATE | — | Upload and scan any PDF resume for ATS score & AI critique |

**CandidateInterviewPrepController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/candidates/me/applications/{applicationId}/interview-prep` | CANDIDATE | — | Generate AI interview prep guide for a shortlisted application |

**InterviewScheduleController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/applications/{applicationId}/interviews` | CANDIDATE | — | List interviews for my application (Candidate) |
| `GET` | `/candidates/me/interviews` | CANDIDATE | — | List all my interviews across all applications (Candidate) |
| `POST` | `/candidates/me/interviews/{interviewId}/confirm` | CANDIDATE | — | Confirm one proposed interview slot (Candidate) |

**GithubSyncController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `DELETE` | `/candidates/me/github` | CANDIDATE | — | Disconnect mine |
| `GET` | `/candidates/me/github` | CANDIDATE | — | Get mine |
| `POST` | `/candidates/me/github/sync` | CANDIDATE | — | Sync mine |
| `GET` | `/candidates/{candidateUserId}/github` | Authenticated | — | Get for candidate |

**BehavioralAssessmentController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/applications/{applicationId}/behavioral` | CANDIDATE | — | Get assigned behavioral assessment scenarios for current candidate |
| `POST` | `/candidates/me/applications/{applicationId}/behavioral/submit` | CANDIDATE | — | Submit candidate responses to behavioral assessment |

**SkillGraphController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/skill-graph/jobs/{jobId}` | CANDIDATE | — | Graph-weighted skill match for current candidate against a job |

**RecommendationController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/recommendations` | CANDIDATE | — | Get personalized hybrid-ranked job recommendations (Redis cached) |

**WorkSampleController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/applications/{applicationId}/work-sample` | CANDIDATE | — | Get assigned work-sample project for current candidate |
| `POST` | `/candidates/me/applications/{applicationId}/work-sample/submit` | CANDIDATE | — | Submit repository URL and architecture notes for work-sample project |

**CandidateAiSettingsController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/ai-settings` | CANDIDATE | — | My AI settings |
| `PUT` | `/candidates/me/ai-settings` | CANDIDATE | — | Update |

**ResumeController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `DELETE` | `/candidates/me/resume` | CANDIDATE | — | Delete |
| `GET` | `/candidates/me/resume` | CANDIDATE | — | Download |
| `POST` | `/candidates/me/resume` | CANDIDATE | — | Upload |

**ProjectController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/candidates/me/projects` | CANDIDATE | — | Add |
| `DELETE` | `/candidates/me/projects/{id}` | CANDIDATE | — | Delete |
| `PUT` | `/candidates/me/projects/{id}` | CANDIDATE | — | Update |

**SavedJobController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me/saved-jobs` | CANDIDATE | — | List |
| `GET` | `/candidates/me/saved-jobs/ids` | CANDIDATE | — | Ids |
| `DELETE` | `/candidates/me/saved-jobs/{jobId}` | CANDIDATE | — | Remove |
| `PUT` | `/candidates/me/saved-jobs/{jobId}` | CANDIDATE | — | Save |

**CandidateProfileController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidates/me` | CANDIDATE | — | Get my profile |
| `PUT` | `/candidates/me` | CANDIDATE | — | Update my profile |
| `GET` | `/candidates/me/completeness` | CANDIDATE | — | Completeness |
| `POST` | `/candidates/me/education` | CANDIDATE | — | Add education |
| `DELETE` | `/candidates/me/education/{id}` | CANDIDATE | — | Delete education |
| `PUT` | `/candidates/me/education/{id}` | CANDIDATE | — | Update education |
| `POST` | `/candidates/me/experience` | CANDIDATE | — | Add experience |
| `DELETE` | `/candidates/me/experience/{id}` | CANDIDATE | — | Delete experience |
| `PUT` | `/candidates/me/experience/{id}` | CANDIDATE | — | Update experience |
| `PUT` | `/candidates/me/skills` | CANDIDATE | — | Replace skills |

### 2.6 Candidate Extras — `/api/v1/candidate` (15)


**CandidateReviewController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `DELETE` | `/candidate/companies/{companyId}/reviews` | CANDIDATE | WRITE | Delete review |
| `POST` | `/candidate/companies/{companyId}/reviews` | CANDIDATE | WRITE | Upsert review |

**CandidateRejectionFeedbackController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidate/applications/{applicationId}/rejection-insights` | CANDIDATE | — | Get insights |

**CandidateOnboardingController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidate/onboarding` | CANDIDATE | — | My plans |
| `PATCH` | `/candidate/onboarding/{planId}/tasks/{taskId}` | CANDIDATE | WRITE | Toggle task |
| `GET` | `/candidate/onboarding/{planId}/tasks/{taskId}/attachment` | CANDIDATE | — | Download attachment |
| `POST` | `/candidate/onboarding/{planId}/tasks/{taskId}/attachment` | CANDIDATE | WRITE | Upload attachment |

**OfferController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidate/applications/{applicationId}/offer` | CANDIDATE | — | Get candidate offer |
| `POST` | `/candidate/applications/{applicationId}/offer/accept` | CANDIDATE | — | Accept offer |
| `POST` | `/candidate/applications/{applicationId}/offer/decline` | CANDIDATE | — | Decline offer |
| `GET` | `/candidate/applications/{applicationId}/offer/pdf` | CANDIDATE | — | Download candidate offer pdf |

**CandidateJobAlertController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/candidate/job-alerts` | CANDIDATE | — | List |
| `POST` | `/candidate/job-alerts` | CANDIDATE | — | Create |
| `DELETE` | `/candidate/job-alerts/{alertId}` | CANDIDATE | — | Delete |
| `PATCH` | `/candidate/job-alerts/{alertId}/toggle` | CANDIDATE | — | Toggle |

### 2.7 Applications — `/api/v1/applications` (2)


**ApplicationMessageController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/applications/{applicationId}/messages` | RECRUITER / CANDIDATE | — | Get message thread for an application and mark incoming messages as read |
| `POST` | `/applications/{applicationId}/messages` | RECRUITER / CANDIDATE | — | Send a direct message on a shortlisted/interview/offer application |

### 2.8 Interviews — `/api/v1/interviews` (1)


**InterviewScheduleController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/interviews/{interviewId}/ics` | RECRUITER / CANDIDATE | — | Download RFC 5545 .ics calendar invite for a confirmed interview |

### 2.9 Live Interview Rooms — `/api/v1/interview-rooms` (4)


**InterviewRoomController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/interview-rooms/{roomKey}/events` | Public | — | Open SSE signaling stream for a live interview room |
| `POST` | `/interview-rooms/{roomKey}/signal` | RECRUITER / CANDIDATE | — | Relay a WebRTC SDP/ICE signal or live code update to the other participant |
| `POST` | `/interview-rooms/{roomKey}/ticket` | RECRUITER / CANDIDATE | — | Authorize and issue a one-time signaling ticket for an interview room |

**CodeExecutionController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/interview-rooms/execute-code` | Authenticated | CODE_EXEC | Execute |

### 2.10 Referrals — `/api/v1/referrals` (4)


**ReferralController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/referrals` | ADMIN / RECRUITER | WRITE | Create an official referral for one of my company's jobs |
| `POST` | `/referrals/claim` | CANDIDATE | WRITE | Claim a referral code as a candidate |
| `GET` | `/referrals/company` | ADMIN / RECRUITER | — | List all referrals for my company's jobs |
| `PATCH` | `/referrals/{id}/hire` | ADMIN / RECRUITER | WRITE | Mark a company referral as HIRED |

### 2.11 Skill Graph — `/api/v1/skill-graph` (1)


**SkillGraphController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/skill-graph/analyze` | Authenticated | — | Analyze naive vs graph-weighted match between two skill sets |

### 2.12 AI — `/api/v1/ai` (1)


**AiQuotaController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/ai/quota` | Authenticated | — | My AI allowance for today |

### 2.13 Media — `/api/v1/media` (3)


**MediaController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `DELETE` | `/media/avatar` | Authenticated | — | Delete current user's profile photo |
| `POST` | `/media/avatar` | Authenticated | — | Upload or replace current user's profile photo (PNG/JPEG/WebP, max 2 MB) |
| `POST` | `/media/company-logo` | RECRUITER | — | Upload or replace recruiter's company logo (PNG/JPEG/WebP, max 2 MB) |

### 2.14 Notifications & SSE — `/api/v1/notifications` (8)


**NotificationController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `DELETE` | `/notifications` | Authenticated | — | Delete many notifications |
| `GET` | `/notifications` | Authenticated | — | List my notifications |
| `POST` | `/notifications/read-all` | Authenticated | — | Mark all notifications as read |
| `GET` | `/notifications/unread-count` | Authenticated | — | Unread count |
| `DELETE` | `/notifications/{id}` | Authenticated | — | Delete one notification |
| `POST` | `/notifications/{id}/read` | Authenticated | — | Mark one notification as read |

**NotificationStreamController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/notifications/stream` | Public | — | Stream |
| `POST` | `/notifications/stream-ticket` | Authenticated | — | Ticket |

### 2.15 Recruiter Portal — `/api/v1/recruiter` (101)


**WebhookController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/webhooks` | RECRUITER | — | List |
| `POST` | `/recruiter/webhooks` | RECRUITER | — | Create |
| `POST` | `/recruiter/webhooks/deliveries/{deliveryId}/retry` | RECRUITER | — | Retry |
| `DELETE` | `/recruiter/webhooks/{id}` | RECRUITER | — | Delete |
| `GET` | `/recruiter/webhooks/{id}/deliveries` | RECRUITER | — | Deliveries |
| `POST` | `/recruiter/webhooks/{id}/test` | RECRUITER | — | Send test |
| `PATCH` | `/recruiter/webhooks/{id}/toggle` | RECRUITER | — | Toggle |

**TenantSecurityController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/tenant/security-posture` | ADMIN / RECRUITER | — | Get active workspace tenant isolation & security posture |

**CompanyTeamController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/team` | RECRUITER | — | Get team |
| `POST` | `/recruiter/team/accept-invite` | RECRUITER | — | Accept invite |
| `POST` | `/recruiter/team/invite` | RECRUITER | — | Invite |
| `DELETE` | `/recruiter/team/{memberId}` | RECRUITER | — | Remove |
| `PATCH` | `/recruiter/team/{memberId}/role` | RECRUITER | — | Update role |

**ProctoringController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/screening/{assignmentId}/integrity-report` | ADMIN / RECRUITER | — | Get proctoring integrity & plagiarism report for a screening assignment |
| `POST` | `/recruiter/screening/{assignmentId}/integrity-report/recompute` | ADMIN / RECRUITER | — | Recompute integrity score and cross-candidate plagiarism similarity |

**ScreeningController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/applications/{applicationId}/screening` | RECRUITER | — | View applicant's screening OA status, score, and proctoring report (Recruiter) |
| `POST` | `/recruiter/applications/{applicationId}/screening-assign` | RECRUITER | — | Assign the job's Round 1 screening test to an applicant |
| `GET` | `/recruiter/jobs/{jobId}/screening-test` | RECRUITER | — | Get a job's Round 1 screening test (Recruiter) |
| `PUT` | `/recruiter/jobs/{jobId}/screening-test` | RECRUITER | — | Create or update a job's Round 1 screening test |
| `POST` | `/recruiter/jobs/{jobId}/screening-test/ai-draft` | RECRUITER | — | AI-draft 5 role-specific screening MCQs for recruiter review |

**RecruiterJobController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/jobs` | RECRUITER | — | List |
| `POST` | `/recruiter/jobs` | RECRUITER | — | Create |
| `DELETE` | `/recruiter/jobs/{id}` | RECRUITER | — | Delete |
| `GET` | `/recruiter/jobs/{id}` | RECRUITER | — | Get |
| `PUT` | `/recruiter/jobs/{id}` | RECRUITER | — | Update |
| `POST` | `/recruiter/jobs/{id}/close` | RECRUITER | — | Close |
| `POST` | `/recruiter/jobs/{id}/publish` | RECRUITER | — | Publish |

**LanguageCheckController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/recruiter/language-check` | RECRUITER | — | Check |

**JobDescriptionController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/recruiter/ai/job-description` | RECRUITER | — | Generate |

**RecruiterBrandController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/career-page` | RECRUITER | — | Get career page |
| `PUT` | `/recruiter/career-page` | RECRUITER | WRITE | Save career page |
| `POST` | `/recruiter/career-page/ai-draft` | RECRUITER | AI | Generate ai draft |
| `GET` | `/recruiter/reviews` | RECRUITER | — | List company reviews |
| `POST` | `/recruiter/reviews/{reviewId}/reply` | RECRUITER | WRITE | Reply to review |

**ApplicantSummaryController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/recruiter/applications/{applicationId}/ai-summary` | RECRUITER | — | Summarise |

**RecruiterScorecardController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/applications/{applicationId}/scorecards` | RECRUITER | — | List |
| `POST` | `/recruiter/applications/{applicationId}/scorecards` | RECRUITER | — | Create |
| `DELETE` | `/recruiter/scorecards/{scorecardId}` | RECRUITER | — | Delete |
| `PUT` | `/recruiter/scorecards/{scorecardId}` | RECRUITER | — | Update |

**RecruiterOutreachController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/recruiter/outreach/ai-draft` | RECRUITER | AI | Draft a 3-step outreach sequence using AI |
| `PATCH` | `/recruiter/outreach/enrollments/{enrollmentId}/status` | RECRUITER | — | Update candidate enrollment status (ACTIVE, PAUSED, REPLIED, STOPPED) |
| `GET` | `/recruiter/outreach/sequences` | RECRUITER | — | List all outreach sequences for the recruiter |
| `POST` | `/recruiter/outreach/sequences` | RECRUITER | — | Create a new multi-step outreach sequence |
| `DELETE` | `/recruiter/outreach/sequences/{sequenceId}` | RECRUITER | — | Delete an outreach sequence |
| `POST` | `/recruiter/outreach/sequences/{sequenceId}/dispatch-now` | RECRUITER | — | Immediately dispatch due outreach emails for a sequence |
| `GET` | `/recruiter/outreach/sequences/{sequenceId}/enrollments` | RECRUITER | — | List enrolled candidates in a sequence |
| `POST` | `/recruiter/outreach/sequences/{sequenceId}/enrollments` | RECRUITER | — | Enroll a candidate in an outreach sequence |
| `PATCH` | `/recruiter/outreach/sequences/{sequenceId}/status` | RECRUITER | — | Pause or resume a sequence |

**KafkaStatusController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/recruiter/events/kafka-ping` | ADMIN / RECRUITER | — | Publish a test hiring event to Apache Kafka |
| `GET` | `/recruiter/events/kafka-status` | ADMIN / RECRUITER | — | Inspect Kafka event bus status and recently consumed events |

**RecruiterReferenceController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/applications/{applicationId}/references` | RECRUITER | — | List reference checks for a candidate application |
| `POST` | `/recruiter/applications/{applicationId}/references` | RECRUITER | — | Send a secure one-time reference check request to a referee |

**RecruiterBulkOpsController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/recruiter/bulk/move-stage` | RECRUITER | — | Bulk move stage |
| `POST` | `/recruiter/bulk/send-email` | RECRUITER | — | Bulk send email |
| `GET` | `/recruiter/bulk/templates` | RECRUITER | — | List templates |
| `POST` | `/recruiter/bulk/templates` | RECRUITER | — | Create template |
| `DELETE` | `/recruiter/bulk/templates/{templateId}` | RECRUITER | — | Delete template |

**RecruiterCandidateController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/candidates/{userId}` | RECRUITER | — | View |

**RecruiterApplicationController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/applications/{id}` | RECRUITER | — | Get |
| `GET` | `/recruiter/applications/{id}/resume` | RECRUITER | — | Resume |
| `PATCH` | `/recruiter/applications/{id}/status` | RECRUITER | — | Change status |
| `GET` | `/recruiter/jobs/{jobId}/applications` | RECRUITER | — | List |
| `GET` | `/recruiter/jobs/{jobId}/applications/summary` | RECRUITER | — | Summary |

**RecruiterTranscriptSummaryController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/interviews/{interviewId}/transcript-summary` | RECRUITER | — | Get saved AI transcript summary for an interview |
| `POST` | `/recruiter/interviews/{interviewId}/transcript-summary` | RECRUITER | AI | Generate or regenerate AI debrief summary from an interview transcript |

**InterviewScheduleController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/applications/{applicationId}/interviews` | RECRUITER | — | List interviews for an application (Recruiter) |
| `POST` | `/recruiter/applications/{applicationId}/interviews` | RECRUITER | — | Propose interview slots for an application (Recruiter) |
| `GET` | `/recruiter/interviews` | RECRUITER | — | List all interviews across all jobs (Recruiter) |
| `POST` | `/recruiter/interviews/{interviewId}/cancel` | RECRUITER | — | Cancel a scheduled or proposed interview with optional reason (Recruiter) |
| `POST` | `/recruiter/interviews/{interviewId}/complete` | RECRUITER | — | Mark an interview as completed and close the live room (Recruiter) |

**RecruiterInterviewKitController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/recruiter/applications/{applicationId}/interview-kit` | RECRUITER | — | Generate AI interview kit for an application |

**RecruiterTalentPoolController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/talent-pool/{candidateUserId}` | RECRUITER | — | Get |
| `POST` | `/recruiter/talent-pool/{candidateUserId}/invite` | RECRUITER | — | Invite |
| `DELETE` | `/recruiter/talent-pool/{candidateUserId}/tags` | RECRUITER | — | Remove tag |
| `POST` | `/recruiter/talent-pool/{candidateUserId}/tags` | RECRUITER | — | Add tag |

**RecruiterOnboardingController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/onboarding` | RECRUITER | — | List company hires |
| `POST` | `/recruiter/onboarding/applications/{applicationId}/start` | RECRUITER | WRITE | Start onboarding |
| `PATCH` | `/recruiter/onboarding/{planId}` | RECRUITER | WRITE | Update plan |
| `POST` | `/recruiter/onboarding/{planId}/tasks` | RECRUITER | WRITE | Add task |
| `DELETE` | `/recruiter/onboarding/{planId}/tasks/{taskId}` | RECRUITER | WRITE | Delete task |
| `PATCH` | `/recruiter/onboarding/{planId}/tasks/{taskId}` | RECRUITER | WRITE | Toggle task |
| `GET` | `/recruiter/onboarding/{planId}/tasks/{taskId}/attachment` | RECRUITER | — | Download attachment |
| `POST` | `/recruiter/onboarding/{planId}/tasks/{taskId}/review` | RECRUITER | WRITE | Review task |

**BehavioralAssessmentController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/applications/{applicationId}/behavioral` | ADMIN / RECRUITER | — | Get behavioral assessment profile for recruiter |
| `POST` | `/recruiter/applications/{applicationId}/behavioral` | ADMIN / RECRUITER | — | Assign behavioral work-style assessment to an applicant |

**SkillGraphController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/jobs/{jobId}/candidates/{candidateUserId}/skill-graph` | ADMIN / RECRUITER | — | Graph-weighted skill match for a candidate against a job (Recruiter view) |

**OfferPredictorController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/recruiter/applications/{applicationId}/offer-prediction` | RECRUITER | — | Predict offer acceptance probability and simulate what-if offer terms |

**OfferController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/applications/{applicationId}/offer` | RECRUITER | — | Get recruiter offer |
| `POST` | `/recruiter/applications/{applicationId}/offer` | RECRUITER | — | Send offer |
| `GET` | `/recruiter/applications/{applicationId}/offer/pdf` | RECRUITER | — | Download recruiter offer pdf |
| `POST` | `/recruiter/applications/{applicationId}/offer/revoke` | RECRUITER | — | Revoke offer |

**WorkSampleController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/applications/{applicationId}/work-sample` | ADMIN / RECRUITER | — | Get work-sample project status for recruiter |
| `POST` | `/recruiter/applications/{applicationId}/work-sample` | ADMIN / RECRUITER | — | Assign a work-sample project to an applicant |
| `POST` | `/recruiter/applications/{applicationId}/work-sample/ai-draft` | ADMIN / RECRUITER | AI | Draft a role-specific work-sample brief using AI |
| `POST` | `/recruiter/applications/{applicationId}/work-sample/evaluate` | ADMIN / RECRUITER | — | Grade a submitted work-sample project on 4 rubric axes |

**CompanyController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/company` | RECRUITER | — | Get mine |
| `POST` | `/recruiter/company` | RECRUITER | — | Create |
| `PUT` | `/recruiter/company` | RECRUITER | — | Update |

**SubscriptionController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/subscription` | ADMIN / RECRUITER | — | Get active workspace plan, quotas, usage counts & billing history |
| `POST` | `/recruiter/subscription/change` | ADMIN / RECRUITER | — | Switch workspace subscription plan (Test Mode) |

**RecruiterAnalyticsController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/recruiter/analytics` | RECRUITER | — | Get hiring analytics for the recruiter's company |

### 2.16 Admin Console — `/api/v1/admin` (30)


**AdminAiController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/ai/health` | ADMIN | — | Circuit breaker and concurrency state |
| `GET` | `/admin/ai/metrics` | ADMIN | — | AI call counts since the last restart |
| `POST` | `/admin/ai/ping` | ADMIN | — | Send one tiny request to the AI |
| `POST` | `/admin/ai/skills-preview` | ADMIN | — | Try the skill suggestions on some text |
| `GET` | `/admin/ai/status` | ADMIN | — | AI settings |
| `GET` | `/admin/ai/usage` | ADMIN | — | AI usage by feature |

**AdminRiskAlertController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/risk-alerts` | ADMIN | — | Run automated trust, spam, and anomaly checks across platform data |

**AdminStatsController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/stats` | ADMIN | — | Stats |
| `GET` | `/admin/stats/trends` | ADMIN | — | Trends |

**AdminCompanyController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/companies` | ADMIN | — | List |
| `POST` | `/admin/companies/{id}/approve` | ADMIN | — | Approve |
| `POST` | `/admin/companies/{id}/reject` | ADMIN | — | Reject |
| `POST` | `/admin/companies/{id}/suspend` | ADMIN | — | Suspend |

**AdminJobController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/jobs` | ADMIN | — | List |
| `POST` | `/admin/jobs/{id}/hide` | ADMIN | — | Hide |
| `POST` | `/admin/jobs/{id}/unhide` | ADMIN | — | Unhide |

**AdminEmailLogController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/email-logs` | ADMIN | — | List |

**AdminJobReportController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/job-reports` | ADMIN | — | List |
| `POST` | `/admin/job-reports/{id}/dismiss` | ADMIN | — | Dismiss |
| `POST` | `/admin/job-reports/{id}/resolve` | ADMIN | — | Resolve |

**AdminApplicationController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/applications` | ADMIN | — | List platform applications and hires |

**AdminUserController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/users` | ADMIN | — | List |
| `GET` | `/admin/users/{id}` | ADMIN | — | Get |
| `POST` | `/admin/users/{id}/block` | ADMIN | — | Block |
| `POST` | `/admin/users/{id}/unblock` | ADMIN | — | Unblock |

**AdminAuditController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/audit-logs` | ADMIN | — | List |

**PlatformFlagController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/platform-flags` | ADMIN | — | List flags |
| `PATCH` | `/admin/platform-flags/{flagKey}` | ADMIN | — | Update flag |

**ComplianceController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/compliance/spam-guard` | ADMIN | — | Spam guard |

**AdminRedisStatusController**

| Method | Path | Access | Rate limit | Operation |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/admin/system/redis-status` | ADMIN | — | Check Redis Pub/Sub connection and ping latency |


---

## 3. Maintaining this document
The catalogue in §2 is generated from controller annotations.
1. Add `@Operation(summary = "…")` to controller methods — the summary becomes the *Operation* column (otherwise the method name is humanised).
2. Regenerate on each release (a script such as `scripts/gen_api_docs.py`), or publish `/v3/api-docs` with Redoc.
3. Request/response schemas live in the OpenAPI document; this file documents behaviour and contracts, not every field.
