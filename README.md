<div align="center">

# HireSphere

**Full-Stack AI Hiring, Proctored Screening, Live Technical Interviewing & Enterprise Observability Platform**

<p>
  <img src="https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring_Boot-4.1.2-6DB33F?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot 4" />
  <img src="https://img.shields.io/badge/PostgreSQL-17-4169E1?style=flat-square&logo=postgresql&logoColor=white" alt="PostgreSQL 17" />
  <img src="https://img.shields.io/badge/Redis-7-DC382D?style=flat-square&logo=redis&logoColor=white" alt="Redis 7" />
  <img src="https://img.shields.io/badge/Apache_Kafka-3.9_KRaft-231F20?style=flat-square&logo=apachekafka&logoColor=white" alt="Apache Kafka 3.9" />
  <img src="https://img.shields.io/badge/Prometheus-Metrics-E6522C?style=flat-square&logo=prometheus&logoColor=white" alt="Prometheus" />
  <img src="https://img.shields.io/badge/Grafana-Dashboards-F46800?style=flat-square&logo=grafana&logoColor=white" alt="Grafana" />
  <img src="https://img.shields.io/badge/React-19_PWA-20232A?style=flat-square&logo=react&logoColor=61DAFB" alt="React 19 PWA" />
  <img src="https://img.shields.io/badge/TypeScript-5-3178C6?style=flat-square&logo=typescript&logoColor=white" alt="TypeScript" />
  <img src="https://img.shields.io/badge/Gemini-AI-8E75B2?style=flat-square&logo=googlegemini&logoColor=white" alt="Gemini AI" />
</p>

[Product Requirements (PRD)](docs/PRD.md) · [System Architecture](docs/ARCHITECTURE.md) · [Database Schema](docs/DATABASE_SCHEMA.md) · [API Reference](docs/API_REFERENCE.md)

</div>

---

## Why HireSphere?

Modern hiring teams juggle 6–8 disconnected tools (job boards, spreadsheets, OA platforms, Zoom, DocuSign, drip-email tools, reference portals) while candidates get ghosted with zero feedback. **HireSphere** unifies the entire hiring lifecycle — from AI sourcing to post-hire onboarding — into a **Multi-Tenant Modular Monolith** backed by **Apache Kafka**, **Redis**, **Prometheus**, and **Grafana**:

- **Ontology-Backed Matching & Hybrid Recommendations:** 51-node weighted **Skill Graph Ontology (`V51`)** (`IMPLIES`, `RELATED_TO`, `PREREQUISITE_OF`) powers both explainable skill scoring and a **4-signal Redis-cached Hybrid Job Recommendation Engine** (`<2ms` cache hits).
- **Zero-PII AI Pipeline & Real-Time SSE Streaming:** Resume and transcript inputs are fenced via `UntrustedText` and PII-redacted before Gemini calls; protected by Circuit Breaker, Bulkhead, Caffeine cache, daily token budgets, deterministic fallbacks, and Java 21 Virtual-Thread SSE streaming.
- **Full Assessment & Live Interview Suite:** Proctored Round 1 OA with **Anti-Cheat Telemetry & k-Shingle Jaccard Plagiarism Detection (`V52`)**, **Work-Sample Mini Projects with 4-Axis Rubric (`V53`)**, **Behavioral Work-Style Assessments (`V54`)**, peer-to-peer WebRTC (`hs-xxxx-xxxx`) + **self-hosted Java 21 / Python 3 / Web Worker JS code execution**, and `.vtt`/`.srt` **Interview Transcript AI Summaries (`V48`)**.
- **Enterprise Multi-Tenancy, Event Bus & Live Observability:** Request-scoped `TenantContext` + `TenantGuard` + SLF4J MDC tracing, distributed Redis Lua rate limiting, RFC 6238 TOTP 2FA/MFA, HMAC-SHA256 signed webhooks, **Apache Kafka 3.9 KRaft** tenant-keyed event bus, **Employer SaaS Subscriptions & Quotas (`V55`)**, and **Micrometer → Prometheus → auto-provisioned Grafana** live dashboards.

---

## Platform Capabilities

| Portal | Capabilities |
| :--- | :--- |
| **Public & External** | Installable **PWA** (Manifest, Offline Service Worker, Branded Boot Splash) · Public Job Board & Company Directory · **Interactive Skill Graph Explorer & Match Simulator (`/skill-graph`)** · **Branded Employer Career Microsites (`/careers/:slug`) & Verified Reviews (`V47`)** · **Passwordless Single-Use Reference Check Form (`/references/:token`, `V50`)** |
| **Candidate** | **Hybrid Personalized Job Recommendations (Redis-Cached)** · Hybrid AI Semantic Job Search · **Job Detail Skill Graph Ontology Match** · Saved Job Alerts · 1-Click AI Resume Parser Auto-Fill · Per-Job AI Cover Letter & Tailoring · SSE Streaming AI Career Coach (`V41`) · Live Salary Insights (`PERCENTILE_CONT`) · Referral Code Claiming (`V42`) · **Proctored OA + Anti-Cheat Telemetry** · **Work-Sample Project Submissions (`V53`)** · **Behavioral Work-Style Assessments (`V54`)** · 5-Turn AI Mock Interview + **Delivery & Filler-Word Analytics** · Post-Hire Onboarding Checklist (`V44`–`V46`) · Digital Offer E-Sign · TOTP 2FA & GDPR Export |
| **Recruiter & Team** | Kanban/List ATS with Stage-Separated Candidate Drawer (`Overview`, `Assessments`, `Offer & Closing`, `Interviews`, `Scorecards`, `AI Kit`, `Background`, `Chat`, `Timeline`) · **Skill Graph Match Breakdown** · **Anti-Cheat Integrity Score & Jaccard Plagiarism Alerts (`V52`)** · **Work-Sample AI Brief Drafter & 4-Axis Rubric (`V53`)** · **Behavioral 5-Axis Profile & Interview Probes (`V54`)** · WebRTC Live Rooms + Self-Hosted Code Sandbox · **Interview Transcript AI Debrief (`V48`)** · **Automated Outreach Sequences (`V49`)** · **5-Signal Offer Acceptance Predictor + What-If Simulator** · **Passwordless Reference Check Automation (`V50`)** · **Branded Career Page Builder (`V47`)** · **Multi-Tenant Security Posture** · **SaaS Billing & Plan Quotas (`V55`)** · Multi-Role Workspace RBAC · Signed Outbound Webhooks (`V40`) |
| **Admin & SRE** | Company Verification · Live Feature Flags & Maintenance Banner · AI Health & Quota Telemetry · Redis Pub/Sub Monitor · Audit & Email Logs · **Prometheus (`/actuator/prometheus`) & Auto-Provisioned Grafana Production Dashboard** · **Apache Kafka KRaft Event Bus** |

---

## System Architecture

```mermaid
flowchart TB
    subgraph Client["Frontend (React 19 PWA + TypeScript + TanStack Query v5)"]
        UI["Public · Candidate · Recruiter · Interviewer · Admin Portals + WebRTC & JS Web Worker"]
    end

    subgraph Backend["Spring Boot 4.1.2 Multi-Tenant Modular Monolith (Java 21)"]
        SEC["Security & Tenancy (HS256 JWT · TOTP 2FA · OAuth2 · Redis Lua Rate Limiter · TenantContext & TenantGuard · RBAC)"]
        CORE["Hiring Core (Jobs · ATS · Skill Graph · Hybrid Recs · Proctoring · Work-Sample · Behavioral · Offers & Predictor · Outreach · References · Subscriptions)"]
        AI["AI Engine (ResilientAiClient · Virtual-Thread SSE Coach · Resume Parser · Transcript Debrief · Outreach Drafter · Closing Playbook · PII Redactor)"]
        RT["Real-Time & Sandbox (SSE Hub · WebRTC Signaling · Self-Hosted Java 21 & Python 3 Runner)"]
    end

    subgraph Infra["Infrastructure & Observability (Docker Compose)"]
        PG[("PostgreSQL 17 (Flyway V1–V55)")]
        RD[("Redis 7 (Cache-Aside · Pub/Sub · Rate Limits · MFA/OAuth)")]
        KF["Apache Kafka 3.9 KRaft (hiresphere.hiring.events)"]
        OBS["Prometheus + Grafana (P95 Latency · JVM · HikariCP · Business Metrics)"]
        MP["Mailpit SMTP"]
        GM["Google Gemini API"]
    end

    UI -->|"REST + SSE"| SEC
    SEC --> CORE & AI & RT
    CORE --> PG
    CORE <-->|"Cache-Aside / Lua"| RD
    CORE -->|"Tenant-Keyed Events"| KF
    RT <-->|"Cluster Fan-out"| RD
    Backend -->|"/actuator/prometheus"| OBS
    CORE -->|"Offers · Outreach · References"| MP
    AI --> GM
```

---

## Real Engineering Challenges Solved

1. **Hibernate 7 `LazyInitializationException` on Live Room Join:** Added `@Transactional(readOnly = true)` to WebRTC ticket issuance so lazy `Interview.slots` expiry validation (`endsAt + 30m`) executes safely within one session.
2. **Stateless OAuth2 + React 19 StrictMode Double-Exchange:** Replaced cookie-based `oauth2Login` with a Redis-backed 5-minute single-use CSRF `state` store + `POST /auth/oauth/exchange` and a `useRef` idempotency guard on the callback page.
3. **Self-Hosted Code Execution Sandbox:** Replaced rate-limited third-party code APIs with browser **Web Workers** (JS, 3s kill-timer) and isolated container execution for **Java 21 & Python 3** (`-Xmx128m`, 5s timeout, 16KB output cap).
4. **Atomic Distributed Rate Limiting & Pure RFC 6238 TOTP 2FA:** Built a single-script Redis ZSET sliding-window Lua limiter (zero TOCTOU races) and RFC 6238 TOTP 2FA with AES-256-GCM encrypted secrets, `last_used_step` replay defense, and SHA-256 backup codes.
5. **Reliable Outbound Webhooks & Apache Kafka KRaft Event Bus:** Dispatched HMAC-SHA256 signed webhooks via `AFTER_COMMIT` with SSRF protection and exponential retries, alongside tenant-keyed **Apache Kafka 3.9 KRaft** event streaming (`hiresphere.hiring.events`) with Micrometer produce/consume counters.
6. **Skill Graph Ontology (`V51`) & Redis-Cached Hybrid Recommendations:** Built a 51-node PostgreSQL weighted directed skill graph (`IMPLIES`, `RELATED_TO`, `PREREQUISITE_OF`) with O(1) alias resolution and 1-hop/2-hop traversal, feeding a 4-signal Hybrid Recommendation Engine with Redis Cache-Aside (`<2ms` hits) and live Prometheus hit/miss metrics.
7. **Anti-Cheat Telemetry & k-Shingle Jaccard Plagiarism Engine (`V52`):** Captured timestamped browser proctoring signals (`TAB_SWITCH`, `PASTE_BURST`, `COPY_ATTEMPT`, `DEVTOOLS_OPEN`) into a weighted Integrity Score (`0–100`) paired with cross-candidate 4-gram Jaccard similarity detection across same-test submissions.
8. **Privacy-Safe Offer Acceptance Predictor & Zero-Auth Reference Checks (`V50`):** Engineered a stateless 5-signal DB offer predictor (anonymized competing demand `COUNT(*)`) with What-If simulation, plus 256-bit single-use expiring magic links with least-privilege `POST /api/v1/public/references/*` security.
9. **Multi-Tenant Hardening & Production Observability:** Enforced `ThreadLocal` `TenantContext` + `TenantGuard` + SLF4J `MDC` (`tenantId`, `userId`) + `X-Tenant-Scope` headers, paired with Micrometer histograms, Prometheus scraping, and an auto-provisioned Grafana dashboard.

---

## Local Quickstart

```bash
# 1. Configure environment variables
cp .env.example .env
# Set JWT_SECRET, GEMINI_API_KEY, GOOGLE/GITHUB OAuth keys, SWAGGER_ENABLED=true

# 2. Start PostgreSQL 17, Redis 7, Kafka 3.9 KRaft, Mailpit, Prometheus, Grafana & Spring Boot API
docker compose --profile app up -d --build

# 3. Start React 19 PWA Frontend (in frontend repository)
npm install && npm run dev
```

| Service | Local URL |
| :--- | :--- |
| **Web Application (PWA)** | `http://localhost:5173` |
| **REST API & Swagger UI** | `http://localhost:8082/swagger-ui.html` |
| **Grafana Live Dashboard** | `http://localhost:3001` (`admin` / `admin`) |
| **Prometheus Metrics** | `http://localhost:9090` |
| **Mailpit Email Inbox** | `http://localhost:8025` |
| **Apache Kafka (KRaft)** | `localhost:9092` |

---

## Engineering Roadmap

- [x] **Phase 0 & 1:** Core Verified ATS, AI Career & Recruiter Co-Pilot, Proctored OA, WebRTC (`hs-xxxx-xxxx`) + Self-Hosted Code Sandbox, PDFBox Digital Offers, Multi-Role Workspace RBAC, Admin Governance & GDPR Export (`V1`–`V38`)
- [x] **Phase 2 (Track 1 — Security & Integrations):** Distributed Redis Lua Rate Limiting, RFC 6238 TOTP 2FA/MFA (`V39`), HMAC-SHA256 Signed Outbound Webhooks (`V40`)
- [x] **Phase 3A (Track 2 — Candidate AI Suite & Market Intelligence):** AI Resume Parser Auto-Fill, Per-Job Cover Letter Tailoring, SSE Streaming AI Career Coach (`V41`), `PERCENTILE_CONT` Salary Insights, Company-Scoped Referrals (`V42`)
- [x] **Phase 3B (Track 3 — Recruiter & Brand Suite):** Post-Hire Onboarding (`V44`–`V46`), Branded Career Pages & Verified Reviews (`V47`), Interview Transcript AI Summary (`V48`), Automated Outreach Sequences (`V49`), 5-Signal Offer Acceptance Predictor, Passwordless Reference Checks (`V50`)
- [x] **Phase 3C (Track 4 — Assessment & AI Depth):** Skill Graph / Ontology (`V51`), Anti-Cheat & Jaccard Plagiarism Telemetry (`V52`), Work-Sample Mini Projects & 4-Axis Rubric (`V53`), Mock Interview Delivery & Filler-Word Analytics, Behavioral Work-Style Assessments (`V54`)
- [x] **Phase 4 (Track 5 — Scale, Event Bus & Observability):** Installable PWA + Branded Boot Splash, Multi-Tenant Hardening (`TenantContext`, `TenantGuard`, MDC), Employer SaaS Subscriptions & Quotas (`V55`), Redis-Cached Hybrid Job Recommendations, Prometheus + Auto-Provisioned Grafana Live Observability, and Apache Kafka 3.9 KRaft Async Event Bus