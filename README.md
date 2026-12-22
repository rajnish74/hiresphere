<div align="center">

# HireSphere

**An AI-assisted hiring platform — job board, applicant tracking, assessments, live technical interviews and offers — in one multi-tenant Spring Boot backend.**

<p>
  <img src="https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring_Boot-4.1.2-6DB33F?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot 4.1.2" />
  <img src="https://img.shields.io/badge/PostgreSQL-17-4169E1?style=flat-square&logo=postgresql&logoColor=white" alt="PostgreSQL 17" />
  <img src="https://img.shields.io/badge/Redis-7-DC382D?style=flat-square&logo=redis&logoColor=white" alt="Redis 7" />
  <img src="https://img.shields.io/badge/Kafka-3.9_KRaft-231F20?style=flat-square&logo=apachekafka&logoColor=white" alt="Kafka 3.9" />
  <img src="https://img.shields.io/badge/Prometheus-Grafana-E6522C?style=flat-square&logo=prometheus&logoColor=white" alt="Prometheus and Grafana" />
  <img src="https://img.shields.io/badge/AI-Google_Gemini-8E75B2?style=flat-square&logo=googlegemini&logoColor=white" alt="Gemini" />
</p>

[Product (PRD)](docs/PRD.md) · [Architecture](docs/ARCHITECTURE.md) · [API Reference](docs/API_REFERENCE.md) · [Database](docs/DATABASE_SCHEMA.md) · [Configuration](docs/CONFIGURATION.md) · [Deployment](docs/DEPLOYMENT.md) · [Testing](docs/TESTING.md) · [Roadmap](docs/ROADMAP.md)

</div>

---

## Table of contents

1. [Why HireSphere](#why-hiresphere)
2. [Feature overview](#feature-overview)
3. [Architecture at a glance](#architecture-at-a-glance)
4. [Tech stack](#tech-stack)
5. [Quick start](#quick-start)
6. [Configuration](#configuration)
7. [Project structure](#project-structure)
8. [API & documentation](#api--documentation)
9. [Testing](#testing)
10. [Observability](#observability)
11. [Security](#security)
12. [Roadmap](#roadmap)
13. [Contributing](#contributing)
14. [License](#license)

---

## Why HireSphere

Hiring teams juggle job boards, spreadsheets, coding-test tools, video calls and e-sign tools, while candidates get little visibility or feedback. HireSphere covers the whole lifecycle in one place:

```
Post job → Discover & apply → Screen → Interview (live video + code) → Scorecards → Offer → Onboard
```

Design principles:

- **Explainable over opaque** — matching uses a weighted skill ontology and returns a breakdown, not just a score.
- **AI that degrades gracefully** — every AI feature has a deterministic fallback, output validators that reject invented facts, PII redaction, quotas and a circuit breaker.
- **Modular monolith** — 53 cohesive packages with clear boundaries so hot spots can be extracted later.

## Feature overview

### Candidates
| Area | Capabilities |
| :--- | :--- |
| Profile | Experience, education, projects, skills, resume upload, completeness score, visibility control, GitHub sync |
| Discovery | Public job board with filters and facets, hybrid semantic + keyword search, saved jobs, job alerts, personalised recommendations (Redis-cached) |
| Apply | Apply wizard with prefill, status timeline, withdraw, in-app messaging with recruiters |
| AI tools | Resume → profile auto-fill (experience, education, projects, skills), per-job cover letter & tailoring, ATS resume scan, streaming Career Coach, 5-turn mock interview with delivery analytics, skill assessments & verified badges |
| Assessments | Screening tests, work-sample projects, behavioural work-style assessment |
| Post-offer | Offer review/accept, onboarding checklist with attachments |
| Account | TOTP 2FA, Google/GitHub sign-in, notification preferences, GDPR data export, referrals |

### Recruiters & hiring teams
| Area | Capabilities |
| :--- | :--- |
| Company & jobs | Company verification workflow, job lifecycle (`DRAFT → PUBLISHED → CLOSED`), AI job-description generator, inclusive-language checker, salary insights |
| ATS | Kanban/list pipeline, bulk actions, email templates, talent pool & re-engagement, candidate tags, applicant email visible to recruiters |
| Evaluation | AI interview kit, scorecards, transcript → AI debrief, proctoring integrity score & similarity check, work-sample rubric, behavioural profile, applicant AI summary |
| Interviewing | Scheduling with ICS invites, WebRTC rooms with signalling, shared code editor with a Java/Python runner (off by default in production; plug in an isolated runner — see [Configuration](docs/CONFIGURATION.md)) |
| Offers & references | PDF offer letters, offer-acceptance predictor, passwordless reference checks, outreach sequences |
| Brand | Career-page builder (`/careers/:slug`), verified company reviews |
| Team & integrations | Workspace roles (`OWNER`, `HIRING_MANAGER`, `INTERVIEWER`), HMAC-signed webhooks, analytics |
| Billing | Plans (Free / Pro / Enterprise), **active-job and team-seat quotas enforced**; paid plans are blocked in production until payments are enabled |

### Administrators
Company verification, user moderation, job & report moderation, audit log, email log, risk alerts, platform stats and trends, live feature flags and maintenance banner, AI health & quota telemetry, Redis and Kafka status.

### Platform
JWT auth with instant revocation (token versioning), refresh-token rotation, Redis sliding-window rate limits with an in-memory fallback, SSRF-checked webhooks, private-by-default metrics endpoint, security headers, SSE notifications via one-time tickets, Kafka event stream for application events, Prometheus metrics, Grafana dashboard, structured JSON logs with request correlation, pluggable file storage (local disk or PostgreSQL).

## Architecture at a glance

```mermaid
flowchart LR
    FE["React PWA<br/>(separate repo)"] -->|REST + SSE| API
    subgraph API["Spring Boot 4 · Java 21 (modular monolith)"]
        direction TB
        SEC["Security: JWT · MFA · OAuth2 · RBAC · rate limits"]
        CORE["Core: jobs · ATS · assessments · interviews · offers"]
        AI["AI engine: resilient client · validators · fallbacks"]
        RT["Realtime: SSE hub · WebRTC signalling · code runner"]
    end
    API --> PG[(PostgreSQL 17)]
    API <--> RD[(Redis 7)]
    API --> KF[[Kafka 3.9]]
    API --> GM[Gemini API]
    API --> MAIL[SMTP / Brevo API]
    PROM[Prometheus] -->|scrape| API
    GRAF[Grafana] --> PROM
```

Details, sequence diagrams and design decisions: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Tech stack

| Layer | Technology |
| :--- | :--- |
| Language / runtime | Java 21 (virtual threads), Maven wrapper |
| Framework | Spring Boot 4.1.2 — Web MVC, Security (OAuth2 resource server), Data JPA / Hibernate 7, Validation, Actuator, Mail, Thymeleaf |
| Data | PostgreSQL 17 + Flyway (V1–V57), Redis 7, Caffeine |
| Messaging | Apache Kafka 3.9 (KRaft), Spring Kafka |
| AI | Google Gemini (REST) incl. embeddings for semantic search |
| Email | SMTP, or Brevo HTTP API when `BREVO_API_KEY` is set |
| Documents | Apache PDFBox 3 (resume parsing, offer-letter PDFs) |
| API docs | springdoc-openapi (Swagger UI) |
| Ops | Docker / Compose, Prometheus, Grafana, GitHub Actions, Dependabot |

## Quick start

### Prerequisites
Java 21, Docker 24+ with Compose v2, and optionally a Gemini API key.

### Option A — everything in Docker
```bash
cp .env.example .env
# edit .env: set JWT_SECRET (openssl rand -base64 48) and optionally GEMINI_API_KEY
docker compose --profile app up -d --build
```

### Option B — dependencies in Docker, API from your IDE (recommended for development)
```bash
cp .env.example .env
docker compose up -d postgres redis mailpit
APP_REDIS_ENABLED=true ./mvnw spring-boot:run      # dev profile, port 8082
```

### Verify
```bash
curl -s http://localhost:8082/actuator/health      # {"status":"UP"}
open  http://localhost:8082/swagger-ui.html
```

| Service | URL | Notes |
| :--- | :--- | :--- |
| API + Swagger UI | http://localhost:8082 | `SWAGGER_ENABLED=true` required outside `dev` |
| Mailpit (captured email) | http://localhost:8025 | Verification & reset emails land here |
| Prometheus | http://localhost:9090 | Scrapes `app:8080` (Docker profile `app`) |
| Grafana | http://localhost:3001 | Local default credentials — change them |
| Kafka (Docker network) | `kafka:9092` | Not reachable from the host without an extra listener |

Compose publishes every port on `127.0.0.1` only; put a reverse proxy in front for remote access.

**Create an admin:** set `ADMIN_EMAIL` and `ADMIN_PASSWORD` before first start; the seeder creates the account. Public signup cannot create admins.

**First flow to try:** register a recruiter → create company → (admin approves) → publish job → register a candidate → apply → move stages as the recruiter.

## Configuration

Everything is environment-driven. The essentials:

| Variable | Purpose | Default |
| :--- | :--- | :--- |
| `JWT_SECRET` | HS256 signing key, ≥ 32 bytes (**required in `prod`**) | dev-only value |
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | PostgreSQL | local Docker |
| `APP_REDIS_ENABLED` | Redis Pub/Sub fan-out (rate limiting also needs Redis) | `false` (Compose sets `true`) |
| `APP_KAFKA_ENABLED` | Kafka producer/consumer | `false` |
| `AI_ENABLED`, `GEMINI_API_KEY`, `GEMINI_MODEL` | AI features | AI off |
| `GOOGLE_CLIENT_ID/SECRET`, `GITHUB_CLIENT_ID/SECRET` | Social login | disabled |
| `MAIL_*`, `BREVO_API_KEY`, `FRONTEND_URL` | Email delivery and link generation | Mailpit |
| `CORS_ALLOWED_ORIGINS` | Allowed browser origins | `localhost:5173,3000` |
| `STORAGE_TYPE`, `STORAGE_DIR` | `local` (disk) or `database` (PostgreSQL) | `local` |
| `CODE_RUNNER_MODE`, `CODE_RUNNER_REMOTE_URL` | `disabled` / `local` / `remote` code runner | `local` in dev, `disabled` in prod |
| `METRICS_TOKEN`, `APP_SECURITY_PUBLIC_METRICS` | Credentials for scraping `/actuator/prometheus` / open it for local stacks | closed |
| `WEBHOOK_REQUIRE_HTTPS` | Only accept `https://` webhook targets | `true` in prod |

Full reference: [docs/CONFIGURATION.md](docs/CONFIGURATION.md).

## Project structure

```
hiresphere/
├── src/main/java/com/hiresphere/
│   ├── auth/ oauth/ user/            # identity, MFA, sessions
│   ├── candidate/ application/ …     # candidate-facing domains
│   ├── recruiter/ job/ team/ …       # employer-facing domains
│   ├── ai/ match/ summary/ …         # AI engine and explainable matching
│   ├── interview/ interviewroom/     # scheduling, WebRTC signalling, code runner
│   ├── notification/ webhook/ events/# eventing & delivery
│   ├── admin/ platform/ compliance/  # governance
│   ├── config/ ratelimit/ tenant/    # cross-cutting
│   └── common/                       # envelope, errors, storage, utils
├── src/main/resources/
│   ├── db/migration/                 # Flyway V1–V57
│   ├── prompts/                      # versioned AI prompt templates
│   └── templates/email/              # Thymeleaf email templates
├── src/test/java/                    # 170 test files
├── observability/                    # Prometheus + Grafana provisioning
├── docs/                             # product, architecture, API, DB, ops docs
├── docker-compose.yml  Dockerfile  .env.example
└── .github/                          # CI + Dependabot
```

Each domain package follows `controller → service → repository → entity`, with DTO records at the edge.

## API & documentation

- **Interactive:** `/swagger-ui.html`, spec at `/v3/api-docs`.
- **Reference:** [docs/API_REFERENCE.md](docs/API_REFERENCE.md) — conventions, auth, errors, SSE, webhooks and a catalogue of all **281** endpoints.
- Success responses use `{ success, message, data, timestamp }`; errors use `{ status, error, message, path, fieldErrors, requestId, timestamp }`.

| Document | Audience |
| :--- | :--- |
| [PRD](docs/PRD.md) | Product, stakeholders |
| [Architecture](docs/ARCHITECTURE.md) | Engineers, reviewers |
| [Database schema](docs/DATABASE_SCHEMA.md) | Engineers, DBAs |
| [Configuration](docs/CONFIGURATION.md) · [Deployment](docs/DEPLOYMENT.md) | DevOps / SRE |
| [Testing](docs/TESTING.md) · [Contributing](CONTRIBUTING.md) | Contributors |
| [Security policy](SECURITY.md) | Security researchers, operators |
| [Roadmap](docs/ROADMAP.md) · [Changelog](CHANGELOG.md) | Everyone |

## Testing

```bash
./mvnw test      # unit + slice tests
./mvnw verify    # full build incl. integration tests
```

170 test files, with the deepest coverage in the AI layer, jobs, notifications, candidates and matching, plus focused suites for rate limiting, client-IP resolution, metrics access, webhook URL validation, tenant isolation, subscription quotas (jobs and seats) and the code runner. See [docs/TESTING.md](docs/TESTING.md) for strategy and targets.

## Observability

- Health: `/actuator/health` (liveness and readiness probes)
- Metrics: `/actuator/prometheus` — HTTP latency histograms, JVM, HikariCP, AI circuit/bulkhead, business gauges, recommendation cache hit/miss, Kafka counters
- Dashboard: Grafana "HireSphere Overview", auto-provisioned from `observability/`
- Logs: ECS-format JSON in `prod`; every line carries `requestId`

## Security

Authentication uses short-lived JWTs with server-side revocation, optional TOTP 2FA, hashed single-use email/reset tokens and login lockout. Credential, AI and code-run endpoints are rate limited; webhooks are HMAC-signed and target URLs are validated against private network ranges; the metrics endpoint is private by default; code execution is disabled in production unless you connect an isolated runner. Report vulnerabilities privately as described in [SECURITY.md](SECURITY.md), and follow the production checklist in [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md#3-production-hardening-checklist).

## Roadmap

Next milestones (full list in [docs/ROADMAP.md](docs/ROADMAP.md)):

1. **Isolation & hardening** — bundled isolated runner service, separate management port, security-header tuning, broader integration tests.
2. **Monetisation** — AI-credit quotas, Razorpay/Stripe billing.
3. **Reliability** — transactional outbox, object storage, scheduler locking.
4. **Growth** — calendar integrations, public API keys, SSO/SCIM, bias dashboard.

## Contributing

Contributions are welcome — please read [CONTRIBUTING.md](CONTRIBUTING.md) (branching, Conventional Commits, test expectations) first.

## License

No license file is present in the repository yet; until one is added, all rights are reserved by the author. Add a `LICENSE` (for example MIT or Apache-2.0) before accepting external contributions.

---

<div align="center"><sub>Built by Rajnish</sub></div>
