# HireSphere — System Architecture

| | |
| :--- | :--- |
| **Version** | 3.0 · 19 Dec 2026 |
| **Style** | Modular monolith, stateless REST + SSE, event-assisted |
| **Runtime** | Java 21 (virtual threads) · Spring Boot 4.1.2 · PostgreSQL 17 · Redis 7 · Kafka 3.9 |

---

## 1. Context

```mermaid
flowchart TB
    C[Candidate browser] & R[Recruiter browser] & A[Admin browser] -->|HTTPS REST / SSE| API
    EXT[Customer systems<br/>HRMS · Slack · Zapier] <-.signed webhooks.- API
    subgraph Platform
        API[HireSphere API<br/>Spring Boot]
        PG[(PostgreSQL)]
        RD[(Redis)]
        KF[[Kafka]]
        FS[(File storage<br/>local disk or PostgreSQL)]
    end
    API --> PG & RD & KF & FS
    API -->|REST| GEM[Google Gemini]
    API -->|OAuth2| GH[Google / GitHub]
    API -->|SMTP or HTTP API| MAIL[Mail provider]
    PROM[Prometheus] -->|/actuator/prometheus| API --> GRAF[Grafana]
```

The React PWA lives in a separate repository and talks only to the public REST/SSE surface.

## 2. Logical architecture

```mermaid
flowchart TB
    subgraph Edge["Edge / cross-cutting (config, ratelimit, tenant, common.web)"]
        F1[RequestIdFilter] --> F2[CORS] --> F3[JWT resource server<br/>+ TokenVersionValidator] --> F4[RateLimitInterceptor] --> F5[WorkspaceRbacInterceptor] --> F6[TenantContextInterceptor]
    end
    Edge --> Controllers
    subgraph Controllers["Controllers (88) — validation, DTO mapping"]
    end
    Controllers --> Services
    subgraph Services["Domain services — transactions, rules, events"]
        ID[auth · oauth · user · mfa]
        CAND[candidate · application · saved/alerts]
        EMP[recruiter · job · team · brand · bulkops · talentpool]
        ASM[screening · proctoring · worksample · behavioral · assessment]
        INT[interview · interviewroom · scorecard · summary]
        OFF[offer · reference · onboarding · referral · outreach]
        MATCH[match · skillgraph · recommendation · semantic]
        AIM[ai · resumescan · mockinterview · coach]
        ADM[admin · platform · compliance · analytics · subscription]
    end
    Services --> Repos[Spring Data JPA repositories] --> PG[(PostgreSQL)]
    Services -->|ApplicationEventPublisher| EVT[Spring events]
    EVT --> L1[Notification listeners] & L2[Webhook listener] & L3[Kafka bridge]
```

**Package convention** — each domain package contains `controller/`, `service/`, `repository/`, `entity/`, `dto/` (some flatter packages colocate files). Cross-package calls go through services, not other domains' repositories.

## 3. Request lifecycle

1. `RequestIdFilter` assigns/echoes `X-Request-Id` and sets MDC `requestId`.
2. CORS (`CorsConfig`, origins from `CORS_ALLOWED_ORIGINS`).
3. Spring Security validates the Bearer JWT (HS256, issuer, expiry); `TokenVersionValidator` compares claim `ver` with the user's current version (cached per node in Caffeine, so revocation may lag by the cache TTL on other nodes).
4. `@PreAuthorize` role checks at controller level; services check ownership (`companyId`, `userId`).
5. MVC interceptors: **rate limit** (annotation-driven policies backed by a Redis Lua sliding window), **workspace RBAC** (maps recruiter endpoints to `OWNER/HIRING_MANAGER/INTERVIEWER`), **tenant context** (sets `TenantContext`, MDC `tenantId`, `userId`).
6. Controller → service (`@Transactional`) → repository.
7. `GlobalExceptionHandler` maps exceptions and validation errors into the error envelope.

## 4. Security architecture

| Concern | Mechanism |
| :--- | :--- |
| Authentication | Password (BCrypt) → access JWT (15 min) + refresh token (7 days, rotation, stored hashed). Optional TOTP step-up. OAuth2 login via Google/GitHub with Redis-held `state`. |
| Session revocation | `users.token_version` bumped on logout-all / password change / block → older JWTs fail validation. |
| Authorization | Global role (`CANDIDATE/RECRUITER/ADMIN`) + workspace role + ownership checks + `ProfileAccessPolicy` for candidate data. |
| Secrets at rest | MFA secrets AES-GCM encrypted; auth/reset tokens and backup codes stored as SHA-256 hashes; webhook secrets generated as `whsec_…`. |
| Abuse control | Login lockout (DB), AI quotas (DB + in-memory), rate-limit policies (`AUTH`, `AI`, `CODE_EXEC`, `WRITE`) backed by a Redis Lua sliding window with an in-memory per-instance fallback, client address from the container (or a configured number of trusted proxy hops), `SpamGuardService`, plan quotas for active jobs and team seats. |
| Outbound safety | `WebhookUrlValidator` resolves the host and rejects loopback, link-local, site-local, multicast, CGNAT, unique-local and `.local/.internal/.localhost` targets; applied on create/update and again at delivery; `https` required in production; redirects disabled; HMAC-signed payloads; timeouts. |
| Code execution | Three modes (`CODE_RUNNER_MODE`): `disabled` (production default), `local` (development: per-run temp dir, stripped environment, source guard, `ulimit` CPU/file/memory limits, 5 s timeout, 16 KB output cap) and `remote` (delegates to an isolated Piston-compatible runner). All modes are `CODE_EXEC` rate limited. |
| Operational endpoints | `/actuator/prometheus` and `/actuator/metrics` require the `ADMIN` role or Basic credentials (`metrics` / `METRICS_TOKEN`) via `MetricsAccessFilter`; health probes stay public. |
| Response headers | `Strict-Transport-Security`, `Referrer-Policy: no-referrer`, `X-Content-Type-Options`, `X-Frame-Options` via Spring Security. |
| Untrusted input to LLM | `UntrustedText` fencing, `PiiRedactor`, schema-constrained JSON output, validators. |
| Transport | TLS terminated at the reverse proxy; `server.forward-headers-strategy=native` in `prod`. |

## 5. AI subsystem

```mermaid
flowchart LR
    SVC[Feature service<br/>JD · Summary · Coach · Mock · Resume] --> PT[PromptTemplate<br/>resources/prompts/*.txt]
    PT --> M[MeteredAiClient<br/>usage + metrics]
    M --> RES[ResilientAiClient]
    subgraph RES[ResilientAiClient]
        direction LR
        UL[AiUserLimiter] --> BH[AiBulkhead] --> CB[AiCircuitBreaker] --> RP[RetryPolicy<br/>backoff + total budget]
    end
    RES --> G[GeminiClient]
    G --> LLM((Gemini))
    SVC --> V[Validators<br/>InventedSkillCheck · ExplanationValidator · SummaryValidator]
    V -- invalid / AI down --> FB[Deterministic template fallback]
    SVC --> CA[(AiResultCache<br/>Caffeine 24h)]
    M --> U[(ai_usage)]
```

Rules: (1) **facts first** — services build a fact sheet from the database and the model only rephrases/organises it; (2) **validate, then trust** — outputs mentioning unknown skills or numbers are discarded; (3) **fallback always** — a disabled client or open breaker still yields a useful template answer; (4) **budgeted** — per-user per-minute, per-user daily and global daily token caps; (5) **observable** — circuit state and bulkhead gauges in Prometheus.

The resume parser extracts experience, education, projects (name, description, tech stack, URL; field aliases tolerated) and skills, always as a preview the candidate confirms.

## 6. Matching, search and recommendations

- **Skill graph** (`skill_nodes` 51, `skill_edges` 72): alias resolution → direct match 1.0, `IMPLIES` partial credit, `RELATED_TO`/`PREREQUISITE_OF` weighted by edge weight; the response lists matched / implied / missing skills (`MatchBreakdown`, `FitLabel`).
- **Semantic search**: job embeddings (`job_embeddings`) generated via Gemini and blended with keyword score. Similarity is computed application-side; move to `pgvector` before very large catalogues.
- **Recommendations** (`HybridRecommendationService`): multi-signal ranking over open jobs, cached per user in Redis (TTL 5 min, hit/miss counter), with a fallback to top open matches.

## 7. Eventing & integrations

```mermaid
sequenceDiagram
    participant S as Service (e.g. JobApplicationService)
    participant E as Spring ApplicationEvent
    participant N as Notification listeners
    participant W as WebhookEventListener
    participant K as HiringKafkaEventBridge
    S->>E: publish ApplicationStatusChangedEvent (in tx)
    E-->>N: AFTER_COMMIT → in-app + email
    E-->>W: AFTER_COMMIT → create deliveries → async HTTP POST (HMAC)
    E-->>K: AFTER_COMMIT → tenant-keyed JSON on hiresphere.hiring.events
```

- **In-process events** drive side effects (`AFTER_COMMIT`); a crash between commit and listener can lose a side effect until a transactional outbox is added.
- **Kafka**: `HiringKafkaEventBridge` publishes `APPLICATION_SUBMITTED` and `APPLICATION_STATUS_CHANGED`; `SubscriptionService` publishes subscription changes. The bundled consumer records counters (including `hiresphere_kafka_events_by_type_total{eventType}`) and the last 20 events (visible via `KafkaStatusController`). Other domain events (jobs, interviews, offers) are not yet streamed.
- **Webhooks**: delivery rows persisted, retried at +1/+5/+15 min, signed `t=…,v1=HMAC`.
- **SSE**: `NotificationStreamHub` keeps emitters per user; with `APP_REDIS_ENABLED=true`, events fan out across nodes via Redis Pub/Sub.
- **Email**: SMTP via Spring Mail, or the Brevo HTTP API when `BREVO_API_KEY` is set (useful where outbound SMTP ports are blocked).

## 8. Data & file storage

See [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md). Principles: Flyway-only DDL, `ddl-auto=validate`, UTC timestamps, soft-delete on core entities, `BaseEntity` auditing, indexes for public search, unique constraints for idempotency.

`FileStorageService` has two implementations selected by `app.storage.type`: `local` (disk volume) and `database` (`stored_files` table, `BYTEA`). Media assets (avatars, logos) can also carry their bytes in `media_assets.data`, which keeps uploads durable on hosts with ephemeral disks.

## 9. Deployment topology

```mermaid
flowchart LR
    U[Users] --> LB[Reverse proxy / LB<br/>TLS · HSTS · XFF overwrite]
    LB --> A1[API replica 1] & A2[API replica N]
    A1 & A2 --> PG[(PostgreSQL primary<br/>+ backups)]
    A1 & A2 --> RD[(Redis)]
    A1 & A2 --> KF[[Kafka]]
    PROM[Prometheus] --> A1 & A2
```

Horizontal-scaling prerequisites: shared storage (`STORAGE_TYPE=database` or object storage), scheduler locking for `@Scheduled` jobs, Redis enabled (SSE fan-out and rate limiting), identical `JWT_SECRET` on every node.

## 10. Observability design

| Signal | Implementation |
| :--- | :--- |
| Metrics | Micrometer → `/actuator/prometheus`; `http.server.requests` histograms; AI circuit/bulkhead gauges; `hiresphere_users_count`, `_jobs_published`, `_applications_count`, `_companies_verified`; `hiresphere_recommendation_cache_total{result}`; `hiresphere_kafka_events_{published,consumed}_total`; `hiresphere_kafka_events_by_type_total{eventType}` |
| Logs | Console, ECS JSON in `prod`; MDC: `requestId`, `tenantId`, `userId` |
| Health | `/actuator/health`, `/liveness`, `/readiness` |
| Dashboards | `observability/grafana/provisioning/dashboards/hiresphere-overview.json` |
| Next | Distributed tracing (OpenTelemetry), Alertmanager rules, pinned Prometheus/Grafana images |

## 11. Architecture decisions

| # | Decision | Rationale | Trade-off |
| :--- | :--- | :--- | :--- |
| ADR-1 | Modular monolith | Fast iteration, one deployable, transactional consistency | Needs discipline to keep boundaries |
| ADR-2 | Stateless JWT + token version | Simple scaling; instant revocation | One extra lookup per request (cached) |
| ADR-3 | HS256 shared secret | Single service | Move to asymmetric keys before multi-service |
| ADR-4 | AI behind `AiClient` with decorators | Swap providers, add resilience orthogonally | Slightly more indirection |
| ADR-5 | Deterministic fallback for every AI feature | Product works without the LLM | Two code paths to test |
| ADR-6 | Flyway + `validate` | Auditable schema history | No auto-DDL convenience |
| ADR-7 | Spring events + Kafka bridge (no outbox yet) | Low complexity now | Side effects are at-most-once |
| ADR-8 | Storage abstraction with local and database backends | Works on any host; durable option without extra services | Large files in PostgreSQL grow backups; object storage is the long-term answer |

Recommended: move these into `docs/adr/NNNN-title.md` as they evolve.
