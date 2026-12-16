<div align="center">

# HireSphere

**Full-Stack AI Hiring, Proctored Screening & Live Technical Interviewing Platform**

<p>
  <img src="https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring_Boot-4.1.2-6DB33F?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot 4" />
  <img src="https://img.shields.io/badge/PostgreSQL-17-4169E1?style=flat-square&logo=postgresql&logoColor=white" alt="PostgreSQL 17" />
  <img src="https://img.shields.io/badge/Redis-7-DC382D?style=flat-square&logo=redis&logoColor=white" alt="Redis 7" />
  <img src="https://img.shields.io/badge/React-19-20232A?style=flat-square&logo=react&logoColor=61DAFB" alt="React 19" />
  <img src="https://img.shields.io/badge/TypeScript-5-3178C6?style=flat-square&logo=typescript&logoColor=white" alt="TypeScript" />
  <img src="https://img.shields.io/badge/Docker-Compose-2496ED?style=flat-square&logo=docker&logoColor=white" alt="Docker" />
  <img src="https://img.shields.io/badge/Gemini-AI-8E75B2?style=flat-square&logo=googlegemini&logoColor=white" alt="Gemini AI" />
</p>

[Product Requirements (PRD)](docs/PRD.md) · [System Architecture](docs/ARCHITECTURE.md) · [Database Schema](docs/DATABASE_SCHEMA.md) · [API Reference](docs/API_REFERENCE.md)

</div>

---

## Why HireSphere?

Modern hiring teams juggle 5–7 disconnected tools (job boards, spreadsheets, OA platforms, Zoom, DocuSign, drip-email tools, reference check portals) while candidates get ghosted with zero feedback. **HireSphere** unifies the entire hiring funnel — from sourcing to post-hire onboarding — into a single **Modular Monolith** designed with strict domain isolation for future **Microservices** extraction:

- **Zero-PII AI Pipeline & Real-Time SSE Streaming:** Resume and transcript inputs are fenced via `UntrustedText` and PII-redacted before Gemini calls; protected by a custom Circuit Breaker, Bulkhead, Caffeine cache, daily token budgets, deterministic fallbacks, and Java 21 Virtual-Thread SSE streaming for the AI Career Coach.
- **Built-in Live Technical Interviews & AI Debriefs:** Peer-to-peer WebRTC video + screen share + shareable room codes (`hs-xxxx-xxxx`) + collaborative code pad with **self-hosted Java 21, Python 3, and browser Web Worker JS execution**, plus `.vtt`/`.srt` **Interview Transcript AI Summaries**.
- **End-to-End Recruiter & Brand Automation:** Custom-themed public `/careers/:slug` microsites with verified reviews, `@Scheduled` multi-step **Automated Outreach Sequences**, live 5-signal **Offer Acceptance Predictor** with What-If Simulator, passwordless 256-bit single-use **Reference Checks**, and **Post-Hire Onboarding Checklists**.
- **Defense-in-Depth Security & Integrations:** Distributed Redis sliding-window rate limiting (atomic Lua script), RFC 6238 TOTP 2FA/MFA (AES-256-GCM encrypted secrets + SHA-256 backup codes), stateless Google/GitHub OAuth2, company workspace RBAC (`OWNER`, `HIRING_MANAGER`, `INTERVIEWER`), Redis Pub/Sub SSE fan-out (`<100ms` UI sync), and HMAC-SHA256 signed outbound webhooks with async retries.

---

## Platform Capabilities

| Portal | Capabilities |
| :--- | :--- |
| **Public & External** | Public Job Board & Company Directory · **Branded Employer Career Microsites (`/careers/:slug`) with Custom Themes, Stepped Hiring Process & Verified Reviews** · **Passwordless Single-Use Reference Check Form (`/references/:token`)** |
| **Candidate** | Hybrid AI Semantic Job Search · Saved Job Alerts (Event-Driven) · **1-Click AI Resume Parser Auto-Fill (Idempotent Deduplication)** · **Per-Job AI Cover Letter & Resume Tailoring** · **SSE Streaming AI Career Coach** · **Live Salary Insights (`P25`/`P50`/`P75` + CTC Benchmark)** · **Referral Code Claiming** · **Post-Hire Onboarding Checklist** · **Verified Company Reviews** · ATS Resume Studio & PDF Critic · 5-Turn AI Mock Interview (Webcam + Voice-to-Text + Video Replay) · Timed Skill Badges · GitHub Repo Auto-Sync · In-App Digital Offer E-Sign · Rejection Skill-Gap Insights · TOTP 2FA & Backup Codes · GDPR JSON Export |
| **Recruiter & Team** | Kanban/List ATS with Blind Screening & Paginated Dashboard Triage · Inline PDF Resume Preview · AI JD Writer & Instant Bias Checker · Neutral AI Applicant Summary · Proctored Round 1 OA (Tab-Switch Tracking + Auto-Shortlist) · Slot Scheduler (`.ics`) · WebRTC Video (`hs-xxxx-xxxx` Room Codes) + Live Code Sandbox · Multi-Round Scorecards · **Interview Transcript AI Summary (`.vtt`/`.srt` Debrief)** · **Automated Outreach Sequences (AI 3-Step Drafter + Drip Scheduler + Stop-on-Reply)** · Server-Side PDFBox Offer Letters · **5-Signal Offer Acceptance Predictor + What-If Simulator + AI Closing Playbook** · **Reference Check Automation (256-bit Magic Links + Live Scorecards)** · **Post-Hire Onboarding Templates** · **Employer Career Page Builder** · Bulk Email Templates · Talent Pool Invites · **Company-Scoped Referral Manager (`INVITED → CLAIMED → HIRED`)** · Multi-Role Workspace RBAC · Signed Outbound Webhooks & Delivery Logs |
| **Admin Governance** | Company Verification · Live Feature Flags & Global Announcement Banner (Zero-Restart) · Automated Spam & Duplicate Job Guard · AI Health & Quota Telemetry · Redis Pub/Sub Monitor · Audit & Email Logs |

---

## System Architecture

```mermaid
flowchart TB
    subgraph Client["Frontend (React 19 + TypeScript + TanStack Query v5)"]
        UI["Public · Candidate · Recruiter · Interviewer · Admin Portals + WebRTC & JS Web Worker"]
    end

    subgraph Backend["Spring Boot 4.1.2 Modular Monolith (Java 21)"]
        SEC["Spring Security (Stateless HS256 JWT · TOTP 2FA · OAuth2 · Redis Rate Limiter · WorkspaceRbacInterceptor)"]
        CORE["Hiring Core (Jobs · ATS · Offers · Predictor · Scorecards · OA · Onboarding · Career Pages · Outreach · References · Referrals · Salary Analytics · Webhooks)"]
        AI["AI Engine (ResilientAiClient · Virtual-Thread SSE Coach · Resume Parser · Cover Letter Tailor · Transcript Debrief · Outreach Drafter · Closing Playbook · PII Redactor)"]
        RT["Real-Time & Sandbox (SSE Hub · WebRTC Signaling · Self-Hosted Java 21 & Python 3 Runner)"]
    end

    subgraph Infra["Infrastructure (Docker Compose)"]
        PG[("PostgreSQL 17 (Flyway V1–V50)")]
        RD[("Redis 7 (Pub/Sub · Rate Limits · MFA/OAuth State)")]
        MP["Mailpit SMTP"]
        GM["Google Gemini API"]
    end

    UI -->|"REST + SSE"| SEC
    SEC --> CORE & AI & RT
    CORE --> PG
    SEC <-->|"Atomic Lua / Challenge TTL"| RD
    RT <-->|"Cluster Fan-out"| RD
    CORE -->|"PDFBox Offers · Outreach Drips · Reference Invites"| MP
    AI --> GM
```

---

## Real Engineering Challenges Solved

1. **Hibernate 7 `LazyInitializationException` on Live Room Join:** Added `@Transactional(readOnly = true)` to WebRTC ticket issuance so lazy `Interview.slots` expiry validation (`endsAt + 30m`) executes safely within one session.
2. **Stateless OAuth2 + React 19 StrictMode Double-Exchange:** Replaced cookie-based `oauth2Login` with a Redis-backed 5-minute single-use CSRF `state` store + `POST /auth/oauth/exchange` (no JWTs in URLs) and a `useRef` idempotency guard on the callback page.
3. **Self-Hosted Code Execution Sandbox:** Replaced rate-limited third-party code APIs with browser **Web Workers** (JS, 3s kill-timer) and isolated container temp-dir execution for **Java 21 & Python 3** (`-Xmx128m`, 5s timeout, 16KB output cap).
4. **Centralized Company Workspace RBAC:** Enforced `INTERVIEWER` write blocks (`403 Forbidden`) in a single `WorkspaceRbacInterceptor` without bloating core services, paired with a role-aware sidebar and automatic email-matched team onboarding.
5. **Real-Time Sync Across Mixed State Layers:** Combined Redis Pub/Sub SSE fan-out with TanStack Query invalidation and a `hiresphere:realtime-sync` event bridge for `<100ms` updates across open drawers and tables.
6. **Atomic Distributed Rate Limiting & TOTP 2FA:** Built a single-script Redis ZSET sliding-window Lua limiter (preventing TOCTOU race conditions) and pure RFC 6238 TOTP 2FA with AES-256-GCM encrypted secrets, `last_used_step` replay defense, SHA-256 backup codes, and 5-minute Redis login challenge tokens.
7. **Reliable Outbound Webhooks After Commit:** Dispatched HMAC-SHA256 signed webhook deliveries asynchronously via `@TransactionalEventListener(AFTER_COMMIT)` with SSRF protection and exponential backoff retries (`1m → 5m → 15m`), ensuring rolled-back transactions never fire ghost events and slow receivers never block core requests.
8. **Java 21 Virtual-Thread SSE AI Streaming & SQL Percentile Analytics:** Streamed Gemini `:streamGenerateContent?alt=sse` chunks over Spring `SseEmitter` on virtual threads with PostgreSQL sliding-window memory (`V41`), and computed live `P25`/`P50`/`P75` compensation percentiles directly in PostgreSQL via `PERCENTILE_CONT`.
9. **Privacy-Safe Offer Acceptance Prediction & What-If Simulation:** Engineered a stateless 5-signal DB scoring engine — Compensation Fit (35 pts), Hiring Velocity (20 pts), Privacy-Safe Competing Demand via anonymized `COUNT(*)` (20 pts, never exposing rival employers), Work Mode & Expiry (15 pts), and `V47` Company Reviews (10 pts) — paired with an interactive What-If Simulator and Gemini `StructuredAi` 3-tip Closing Playbook with deterministic fallback.
10. **Zero-Auth Single-Use Reference Checks & Scheduled Outreach Drips:** Issued 256-bit `SecureRandom` Base64URL magic tokens (`V50`) with 14-day expiry, single-use submission locks, and least-privilege `POST /api/v1/public/references/*` security rules, alongside an `@Scheduled` multi-step outreach worker (`V49`) featuring `HtmlUtils`-escaped `{{mergeTags}}` and automatic stop-on-reply enrollment cancellation.

---

## Local Quickstart

```bash
# 1. Configure environment variables
cp .env.example .env
# Set JWT_SECRET, GEMINI_API_KEY, GOOGLE/GITHUB OAuth keys, SWAGGER_ENABLED=true

# 2. Start PostgreSQL 17, Redis 7, Mailpit, and Spring Boot API
docker compose --profile app up -d --build

# 3. Start React 19 Frontend (in frontend repository)
npm install && npm run dev
```

| Service | Local URL |
| :--- | :--- |
| **Web Application** | `http://localhost:5173` |
| **REST API & Swagger UI** | `http://localhost:8082/swagger-ui.html` |
| **Mailpit Email Inbox** | `http://localhost:8025` |

---

## Engineering Roadmap

- [x] **Phase 0 & 1:** Core Verified ATS, AI Career & Recruiter Co-Pilot, Proctored OA, WebRTC (`hs-xxxx-xxxx` Room Codes) + Self-Hosted Code Sandbox, PDFBox Digital Offers, Multi-Role Workspace RBAC, Admin Governance & GDPR Export (`V1`–`V38`)
- [x] **Phase 2 (Track 1 — Security & Integrations):** Distributed Redis Sliding-Window Rate Limiting (Atomic Lua), Pure RFC 6238 TOTP 2FA/MFA + Backup Codes (`V39`), and HMAC-SHA256 Signed Outbound Employer Webhooks with Async Retry & Delivery Logs (`V40`)
- [x] **Phase 3A (Track 2 — Candidate AI Suite & Market Intelligence):** 1-Click AI Resume Parser Auto-Fill (with Idempotent Deduplication), Per-Job Cover Letter & Resume Tailoring, SSE Streaming AI Career Coach (`V41`), PostgreSQL `PERCENTILE_CONT` Salary Insights Explorer, and Company-Scoped Referral System (`V42`)
- [x] **Phase 3B (Track 3 — Recruiter & Brand Suite):** Post-Hire Onboarding Checklist (`V44`–`V46`), Employer Career Page Builder & Verified Company Reviews (`V47`), Interview Transcript AI Summary (`V48`), Automated Outreach Sequences (`V49`), 5-Signal Offer Acceptance Predictor + What-If Simulator, and Passwordless Reference Check Automation (`V50`)
- [ ] **Phase 3C (Track 4 — Assessment & AI Depth):** Skill Graph / Ontology (`V51`), Anti-Cheat & Plagiarism Telemetry, Work-Sample Project Tests, Mock Interview Delivery & Filler-Word Analytics, Behavioral Assessments
- [ ] **Phase 4 (Track 5 — Scale & Microservices):** PWA, Multi-Tenant Hardening, Campus Module, Prometheus + Grafana Observability, Testcontainers Integration Suite, Apache Kafka Event Bus & Strangler Fig Microservices Extraction (`core-hiring`, `ai-intelligence`, `notification-realtime`) behind Spring Cloud Gateway