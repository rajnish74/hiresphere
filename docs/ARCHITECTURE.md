# HireSphere — System Architecture & Engineering Decisions

## 1. Architectural Style: Modular Monolith Ready for Microservices

HireSphere is structured as a **package-isolated Modular Monolith** in Spring Boot 4.1.2 (Java 21). Every business domain lives in its own top-level package under `com.hiresphere.*` with isolated entities, repositories, DTOs, services, and controllers, communicating across domains via explicit service interfaces or Spring `ApplicationEvent`s.

### Domain Package Map

| Domain Group | Packages | Responsibility |
| :--- | :--- | :--- |
| **Identity, Security & Guardrails** | `auth`, `auth.mfa`, `oauth`, `ratelimit`, `user`, `team` | Stateless JWT, Refresh Token rotation, RFC 6238 TOTP 2FA/MFA, Google/GitHub OAuth2, Distributed Redis Lua Rate Limiter, Company Workspace RBAC (`WorkspaceRbacInterceptor`) |
| **Core Hiring & ATS** | `recruiter`, `job`, `job.salary`, `candidate`, `application`, `bulkops`, `talentpool`, `referral`, `offer`, `scorecard`, `feedback` | Companies, Jobs, SQL Salary Percentiles, Candidate 360° Profiles, ATS Lifecycle, Company-Scoped Referrals, Digital PDFBox Offers, Multi-round Scorecards, Bulk Email Templates, Talent Pool, Rejection Insights |
| **Screening & Live Interviews** | `screening`, `assessment`, `interview`, `interviewroom` | Proctored Round 1 OA, Verified Skill Assessments, Slot Scheduler (`.ics`), WebRTC P2P Signaling (`hs-xxxx-xxxx` Room Codes) & Self-Hosted Code Runner |
| **AI Intelligence** | `ai`, `ai.resume`, `ai.coach`, `match`, `resumescan`, `mockinterview`, `semantic`, `summary`, `job.jd`, `job.language` | Resilient Gemini Client, Resume Profile Parser, Per-Job Cover Letter & Resume Tailoring, Virtual-Thread SSE Career Coach, Hybrid Semantic Embeddings, ATS PDF Critic, Mock Interviewer, JD Writer, Bias Checker, Applicant Summarizer |
| **Real-Time, Comms & Integrations** | `notification`, `realtime`, `messaging`, `jobalert`, `media`, `webhook` | SSE Hub, Redis Pub/Sub Fan-out, Application Chat, Saved Job Alerts, Persistent Media Storage, HMAC-SHA256 Signed Outbound Webhooks |
| **Governance & Analytics** | `admin`, `analytics`, `platform`, `compliance`, `github`, `publicapi` | Admin Ops, Recruiter Analytics, Live Feature Flags, Spam/Duplicate Guard, GDPR Data Export, GitHub Sync |

---

## 2. Real-Time Synchronization & Horizontal Scaling (SSE + Redis Pub/Sub)

```mermaid
sequenceDiagram
    participant Cand as "Candidate Browser"
    participant InstA as "HireSphere Instance A"
    participant Redis as "Redis 7 Pub/Sub"
    participant InstB as "HireSphere Instance B"
    participant Rec as "Recruiter Browser"

    Cand->>InstA: "POST /candidate/applications/{id}/offer/accept"
    InstA->>InstA: "Update Offer=ACCEPTED & Application=HIRED"
    InstA->>Redis: "PUBLISH hiresphere:sse:user:{recruiterId}"
    Redis-->>InstA: "Deliver to subscribers"
    Redis-->>InstB: "Deliver to subscribers"
    InstB-->>Rec: "SSE Event (notification / sync)"
    Rec->>Rec: "useRealtimeSync invalidates TanStack Query + dispatches hiresphere:realtime-sync"
```

- **Why SSE over WebSockets for Notifications:** Notifications and query invalidations are unidirectional server-to-client pushes. SSE runs over standard HTTP/1.1 & HTTP/2, auto-reconnects natively, and avoids WebSocket sticky-session overhead.
- **One-Time SSE Tickets:** Because browser `EventSource` cannot send custom `Authorization: Bearer` headers, clients request a short-lived one-time ticket (`StreamTicketService`) over authenticated REST before opening the SSE stream.
- **Graceful Local Fallback:** `NotificationStreamHub` injects `ObjectProvider<SseClusterPublisher>` so local single-node dev works seamlessly even if Redis is offline.

---

## 3. Built-in WebRTC Video Room & Self-Hosted Code Sandbox

- **Signaling & Room Codes:** Uses authenticated REST (`POST /api/v1/interview-rooms/{roomKey}/signal`) + room-scoped SSE (`GET /api/v1/interview-rooms/{roomKey}/events`) accepting either numeric IDs or shareable room codes (`hs-xxxx-xxxx`) to exchange SDP offers/answers, ICE candidates, room-ended signals, and live collaborative code updates.
- **Room Security:** `@Transactional(readOnly = true)` ticket issuance validates participant identity (`recruiterUserId` or `candidateUserId`), rejects `CANCELLED` and `COMPLETED` interviews, and enforces an automatic `endsAt + 30 minutes` room expiry window.
- **Dual-Layer Sandboxed Code Execution:**
    - **JavaScript:** Executed client-side inside an isolated Blob **Web Worker** with a 3-second infinite-loop termination timer.
    - **Java 21 & Python 3:** Executed server-side inside the container (`eclipse-temurin:21-jdk-alpine` + `python3`) via `CodeExecutionController` using an isolated temporary directory (`Files.createTempDirectory`), `-Xmx128m` JVM heap cap, 5-second `Process.waitFor` kill timeout, 16KB output cap, and guaranteed `finally` directory cleanup.

---

## 4. AI Resilience, Zero-PII & Cost Governance

Every Gemini call flows through `ResilientAiClient` and `MeteredAiClient`:
1. **PII Redaction & Prompt-Injection Defense:** `PiiRedactor` strips emails, phone numbers, and personal identifiers from extracted PDF resumes before LLM prompts are built, and `UntrustedText.wrap(...)` isolates all user, resume, and JD text inside randomized boundaries.
2. **Fault Tolerance:** Custom `AiCircuitBreaker` (5 failure threshold, 30s open window), `AiBulkhead` (max 4 concurrent calls, 2s acquire timeout), and `RetryPolicy` (exponential backoff).
3. **Quota & Caching:** Per-user per-minute rate limits (`10 req/min`), daily token budgets (`50,000` user / `1,000,000` global), and `AiResultCache` (Caffeine 24h TTL) to eliminate redundant LLM calls.
4. **Deterministic Fallbacks:** If Gemini is disabled or degraded, JD generation, applicant summaries, and semantic search fall back gracefully to structured templates or trigram/keyword ranking.

---

## 5. Defense-in-Depth Security (Rate Limiting, TOTP 2FA, OAuth2 & RBAC)

- **Distributed Redis Sliding-Window Rate Limiting (`com.hiresphere.ratelimit`):** Spring `HandlerInterceptor` reads `@RateLimit(RateLimitPolicy)` and executes a single atomic Redis Lua script (`ZREMRANGEBYSCORE` + `ZCARD` + `ZADD` + `PEXPIRE`) on a per-client ZSET, eliminating fixed-window boundary bursts and TOCTOU race conditions. Emits `Retry-After` and `X-RateLimit-*` headers and fails open gracefully if Redis is unavailable.
- **Two-Factor Authentication / TOTP MFA (`com.hiresphere.auth.mfa`):** Pure Java RFC 6238 HMAC-SHA1 TOTP (`TotpGenerator`) with 30-second time slices, `±1` step clock-skew tolerance, constant-time `MessageDigest.isEqual` comparison, and `last_used_step` replay defense. TOTP secrets are encrypted at rest with **AES-256-GCM** (random 12-byte IV per record); 8 recovery backup codes are stored as **SHA-256** hashes; Gate 1 login issues a 5-minute Redis `mfaChallengeToken` (`MfaChallengeStore`) instead of JWTs until Gate 2 OTP verification succeeds.
- **Stateless OAuth2 (`com.hiresphere.oauth`):** Avoids Spring Security `JSESSIONID` cookies by storing a 24-byte cryptographic `state` in Redis (5-minute TTL, single-use) and exchanging authorization codes server-to-server via `POST /api/v1/auth/oauth/exchange`. Never exposes JWTs in browser redirect URLs.
- **Workspace RBAC (`WorkspaceRbacInterceptor`):** Intercepts mutating requests (`POST`, `PUT`, `PATCH`, `DELETE`) on `/api/v1/recruiter/jobs/**`, `/api/v1/recruiter/bulk/**`, `/api/v1/recruiter/applications/{id}/status`, and `/api/v1/recruiter/applications/{id}/offer/**`, rejecting `INTERVIEWER` accounts with `403 Forbidden` while permitting `GET` reads, Scorecards, AI Kit, and Video Room participation.

---

## 6. Event-Driven Outbound Webhooks (`com.hiresphere.webhook`)

- **After-Commit Async Dispatch:** `WebhookEventListener` listens via `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` alongside offer/interview hooks so rolled-back DB transactions never emit ghost webhooks and slow third-party receivers never block user requests.
- **HMAC-SHA256 Signing:** Every outbound HTTP POST carries `X-HireSphere-Event`, `X-HireSphere-Delivery`, and `X-HireSphere-Signature: t=<epochSeconds>,v1=<hmac_sha256(secret, epoch + "." + body)>`, enabling receivers to verify payload authenticity and reject stale replays.
- **SSRF Guard & Backoff Retries:** Endpoint registration blocks `localhost`, `127.*`, `0.0.0.0`, `::1`, and `169.254.*` cloud metadata hosts. Failed deliveries (`non-2xx` or timeout) transition to `RETRYING` with exponential backoff (`1m → 5m → 15m`) picked up by a `@Scheduled(fixedDelay = 30_000)` worker using a PostgreSQL partial index.

---

## 7. Real-Time AI Streaming & SQL Compensation Analytics (Track 2)

- **SSE Token Streaming (`com.hiresphere.ai.coach`):** `CareerCoachStreamService` prepares the candidate profile + 10-turn sliding-window history inside a short `@Transactional` call, persists the `USER` message, and then spawns a **Java 21 Virtual Thread** (`Thread.startVirtualThread`) that consumes Gemini's `:streamGenerateContent?alt=sse` via `java.net.http.HttpClient` and forwards token chunks over Spring `SseEmitter` (`text/event-stream`). On completion, the full assistant reply is persisted to `career_coach_messages` (`V41`).
- **Database-Native Percentile Analytics (`com.hiresphere.job.salary`):** `SalaryInsightsService` delegates annualization (`MONTH × 12`, `HOUR × 2000`, `YEAR × 1`) and exact `PERCENTILE_CONT(0.25 / 0.50 / 0.75)` aggregations directly to PostgreSQL via parameterized `JdbcTemplate` queries with zero N+1 overhead.
- **Company-Scoped Referrals (`com.hiresphere.referral`):** Enforces recruiter company ownership via `jobRepository.findByIdAndCompanyId`, generates crypto-random `REF-XXXXXXXX` single-use codes, prevents self-referrals/self-claims, and batch-loads jobs and referrer profiles to avoid N+1 queries.

---

## 8. Strangler Fig Microservices Extraction Roadmap

Because all domains are already package-isolated and event-coupled (`JobPublishedEvent`, `ApplicationSubmittedEvent`, `ApplicationStatusChangedEvent`, `InAppNotificationCreatedEvent`), the planned distributed evolution follows 3 clean phases:

1. **Phase 1 — Observability & Automated Integration Testing:** Micrometer + Prometheus + Grafana dashboards in `docker-compose.yml` and Testcontainers (real Postgres 17 + Redis 7) integration suites.
2. **Phase 2 — Async Event Bus (Apache Kafka):** Replace in-process Spring events with Kafka topics (`job.published`, `application.stage.changed`, `screening.submitted`, `offer.responded`) with idempotent consumers and Dead-Letter Topics (DLT).
3. **Phase 3 — 3-Service Split behind Spring Cloud Gateway:**
    - **`core-hiring-service`** — Auth, TOTP MFA, OAuth2, Jobs, Salary Analytics, Referrals, Applications, Offers, Scorecards, Screening OA