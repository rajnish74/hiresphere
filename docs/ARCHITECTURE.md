# HireSphere — System Architecture & Engineering Decisions

## 1. Architectural Style: Modular Monolith Ready for Microservices

HireSphere is structured as a **package-isolated Modular Monolith** in Spring Boot 4.1.2 (Java 21). Every business domain lives in its own top-level package under `com.hiresphere.*` with isolated entities, repositories, DTOs, services, and controllers, communicating across domains via explicit service interfaces or Spring `ApplicationEvent`s.

### Domain Package Map

| Domain Group | Packages | Responsibility |
| :--- | :--- | :--- |
| **Identity & Access** | `auth`, `oauth`, `user`, `team` | Stateless JWT, Refresh Token rotation, Google/GitHub OAuth2, Company Workspace RBAC (`WorkspaceRbacInterceptor`) |
| **Core Hiring & ATS** | `recruiter`, `job`, `candidate`, `application`, `bulkops`, `talentpool`, `offer`, `scorecard`, `feedback` | Companies, Jobs, Candidate 360° Profiles, ATS Lifecycle, Digital PDFBox Offers, Multi-round Scorecards, Bulk Email Templates, Talent Pool, Rejection Insights |
| **Screening & Live Interviews** | `screening`, `assessment`, `interview`, `interviewroom` | Proctored Round 1 OA, Verified Skill Assessments, Slot Scheduler (`.ics`), WebRTC P2P Signaling & Self-Hosted Code Runner |
| **AI Intelligence** | `ai`, `match`, `resumescan`, `mockinterview`, `semantic`, `summary`, `job.jd`, `job.language` | Resilient Gemini Client, Hybrid Semantic Embeddings, ATS PDF Critic, Mock Interviewer, JD Writer, Bias Checker, Applicant Summarizer |
| **Real-Time & Comms** | `notification`, `realtime`, `messaging`, `jobalert`, `media` | SSE Hub, Redis Pub/Sub Fan-out, Application Chat, Saved Job Alerts, Persistent Media Storage |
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

- **Signaling:** Uses authenticated REST (`POST /api/v1/interview-rooms/{id}/signal`) + room-scoped SSE (`GET /api/v1/interview-rooms/{id}/events`) to exchange SDP offers/answers, ICE candidates, and live collaborative code updates without requiring a separate WebSocket broker.
- **Room Security:** `@Transactional(readOnly = true)` ticket issuance validates participant identity (`recruiterUserId` or `candidateUserId`), rejects `CANCELLED` interviews, and enforces an automatic `endsAt + 30 minutes` room expiry window.
- **Dual-Layer Sandboxed Code Execution:**
  - **JavaScript:** Executed client-side inside an isolated Blob **Web Worker** with a 3-second infinite-loop termination timer.
  - **Java 21 & Python 3:** Executed server-side inside the container (`eclipse-temurin:21-jdk-alpine` + `python3`) via `CodeExecutionController` using an isolated temporary directory (`Files.createTempDirectory`), `-Xmx128m` JVM heap cap, 5-second `Process.waitFor` kill timeout, 16KB output cap, and guaranteed `finally` directory cleanup.

---

## 4. AI Resilience, Zero-PII & Cost Governance

Every Gemini call flows through `ResilientAiClient` and `MeteredAiClient`:
1. **PII Redaction:** `PiiRedactor` strips emails, phone numbers, and personal identifiers from extracted PDF resumes before LLM prompts are built.
2. **Fault Tolerance:** Custom `AiCircuitBreaker` (5 failure threshold, 30s open window), `AiBulkhead` (max 4 concurrent calls, 2s acquire timeout), and `RetryPolicy` (exponential backoff).
3. **Quota & Caching:** Per-user per-minute rate limits (`10 req/min`), daily token budgets (`50,000` user / `1,000,000` global), and `AiResultCache` (Caffeine 24h TTL) to eliminate redundant LLM calls.
4. **Deterministic Fallbacks:** If Gemini is disabled or degraded, JD generation, applicant summaries, and semantic search fall back gracefully to structured templates or trigram/keyword ranking.

---

## 5. Stateless OAuth2 & Workspace RBAC Enforcement

- **Stateless OAuth2 (`com.hiresphere.oauth`):** Avoids Spring Security `JSESSIONID` cookies by storing a 24-byte cryptographic `state` in Redis (5-minute TTL, single-use) and exchanging authorization codes server-to-server via `POST /api/v1/auth/oauth/exchange`. Never exposes JWTs in browser redirect URLs.
- **Workspace RBAC (`WorkspaceRbacInterceptor`):** Intercepts mutating requests (`POST`, `PUT`, `PATCH`, `DELETE`) on `/api/v1/recruiter/jobs/**`, `/api/v1/recruiter/bulk/**`, `/api/v1/recruiter/applications/{id}/status`, and `/api/v1/recruiter/applications/{id}/offer/**`, rejecting `INTERVIEWER` accounts with `403 Forbidden` while permitting `GET` reads, Scorecards, AI Kit, and Video Room participation.

---

## 6. Strangler Fig Microservices Extraction Roadmap

Because all domains are already package-isolated and event-coupled (`JobPublishedEvent`, `ApplicationStatusChangedEvent`, `InAppNotificationCreatedEvent`), the planned distributed evolution follows 3 clean phases:

1. **Phase 1 — Production Hardening:** Redis Bucket4j distributed rate limiting, Micrometer + Prometheus + Grafana dashboards in `docker-compose.yml`, and Testcontainers (real Postgres 17 + Redis 7) integration tests.
2. **Phase 2 — Async Event Bus (Apache Kafka):** Replace in-process Spring events with Kafka topics (`job.published`, `application.stage.changed`, `screening.submitted`, `offer.responded`) with idempotent consumers and Dead-Letter Topics (DLT).
3. **Phase 3 — 3-Service Split behind Spring Cloud Gateway:**
   - **`core-hiring-service`** — Auth, OAuth2, Jobs, Applications, Offers, Scorecards, Screening OA, Team RBAC.
   - **`ai-intelligence-service`** — Resume ATS Scan, Mock Interview, Interview Kit, Semantic Embeddings, JD Writer (scales independently on LLM I/O).
   - **`notification-realtime-service`** — SSE Hub, Redis Pub/Sub, Email/PDF Dispatch, Job Alerts, Kafka Consumers.
   - **Distributed Tracing:** OpenTelemetry + Zipkin/Jaeger propagating trace IDs across Gateway → Core → Kafka → AI.
