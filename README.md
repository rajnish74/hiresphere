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

Modern hiring teams juggle 5–7 disconnected tools (job boards, spreadsheets, OA platforms, Zoom, DocuSign) while candidates get ghosted with zero feedback. **HireSphere** unifies the entire hiring funnel into a single **Modular Monolith** designed with strict domain isolation for future **Microservices** extraction:

- **Zero-PII AI Pipeline:** Resume text is redacted before Gemini calls; protected by a custom Circuit Breaker, Bulkhead, Caffeine cache, and daily token budgets.
- **Built-in Live Technical Interviews:** Peer-to-peer WebRTC video + screen share + collaborative code pad with **self-hosted Java 21, Python 3, and browser Web Worker JS execution**.
- **Real-Time & Multi-Role Ready:** Redis Pub/Sub SSE fan-out (`<100ms` UI sync), stateless Google/GitHub OAuth2, and company workspace RBAC (`OWNER`, `HIRING_MANAGER`, `INTERVIEWER`).

---

## Platform Capabilities

| Portal | Capabilities |
| :--- | :--- |
| **Candidate** | Hybrid AI Semantic Job Search · Saved Job Alerts (Event-Driven) · ATS Resume Studio & PDF Critic · 5-Turn AI Mock Interview (Webcam + Voice-to-Text + Video Replay) · Timed Skill Badges · GitHub Repo Auto-Sync · In-App Digital Offer E-Sign · Rejection Skill-Gap Insights · GDPR JSON Export |
| **Recruiter & Team** | Kanban/List ATS with Blind Screening · Inline PDF Resume Preview · AI JD Writer & Instant Bias Checker · Neutral AI Applicant Summary · Proctored Round 1 OA (Tab-Switch Tracking + Auto-Shortlist) · Slot Scheduler (`.ics`) · WebRTC Video + Live Code Sandbox · Multi-Round Scorecards · Server-Side PDFBox Offer Letters · Bulk Email Templates · Talent Pool Invites · Multi-Role Workspace RBAC |
| **Admin Governance** | Company Verification · Live Feature Flags & Global Announcement Banner (Zero-Restart) · Automated Spam & Duplicate Job Guard · AI Health & Quota Telemetry · Redis Pub/Sub Monitor · Audit & Email Logs |

---

## System Architecture

```mermaid
flowchart TB
    subgraph Client["Frontend (React 19 + TypeScript + TanStack Query v5)"]
        UI["Candidate · Recruiter · Interviewer · Admin Portals + WebRTC & JS Web Worker"]
    end

    subgraph Backend["Spring Boot 4.1.2 Modular Monolith (Java 21)"]
        SEC["Spring Security (Stateless HS256 JWT · OAuth2 · WorkspaceRbacInterceptor)"]
        CORE["Hiring Core (Jobs · ATS · Offers · Scorecards · OA · Bulk Ops · Talent Pool · Team)"]
        AI["AI Engine (ResilientAiClient · Circuit Breaker · Bulkhead · Cache · PII Redactor)"]
        RT["Real-Time & Sandbox (SSE Hub · WebRTC Signaling · Self-Hosted Java 21 & Python 3 Runner)"]
    end

    subgraph Infra["Infrastructure (Docker Compose)"]
        PG[("PostgreSQL 17 (Flyway V1–V37)")]
        RD[("Redis 7 (Pub/Sub + OAuth State)")]
        MP["Mailpit SMTP"]
        GM["Google Gemini API"]
    end

    UI -->|"REST + SSE"| SEC
    SEC --> CORE & AI & RT
    CORE --> PG
    RT <-->|"Cluster Fan-out"| RD
    CORE -->|"PDFBox Offer PDFs + Alerts"| MP
    AI --> GM
```

---

## Real Engineering Challenges Solved

1. **Hibernate 7 `LazyInitializationException` on Live Room Join:** Added `@Transactional(readOnly = true)` to WebRTC ticket issuance so lazy `Interview.slots` expiry validation (`endsAt + 30m`) executes safely within one session.
2. **Stateless OAuth2 + React 19 StrictMode Double-Exchange:** Replaced cookie-based `oauth2Login` with a Redis-backed 5-minute single-use CSRF `state` store + `POST /auth/oauth/exchange` (no JWTs in URLs) and a `useRef` idempotency guard on the callback page.
3. **Self-Hosted Code Execution Sandbox:** Replaced rate-limited third-party code APIs with browser **Web Workers** (JS, 3s kill-timer) and isolated container temp-dir execution for **Java 21 & Python 3** (`-Xmx128m`, 5s timeout, 16KB output cap).
4. **Centralized Company Workspace RBAC:** Enforced `INTERVIEWER` write blocks (`403 Forbidden`) in a single `WorkspaceRbacInterceptor` without bloating core services, paired with a role-aware sidebar and automatic email-matched team onboarding.
5. **Real-Time Sync Across Mixed State Layers:** Combined Redis Pub/Sub SSE fan-out with TanStack Query invalidation and a `hiresphere:realtime-sync` event bridge for `<100ms` updates across open drawers and tables.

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

- [x] **Phase 0 & 1:** Core Verified ATS, AI Career & Recruiter Co-Pilot, Proctored OA, WebRTC + Self-Hosted Code Sandbox, PDFBox Digital Offers, Multi-Role Workspace RBAC, Admin Governance & GDPR Export (`V1`–`V37`)
- [ ] **Phase 2:** Hybrid Job & Candidate Recommendation Engine + HMAC-SHA256 Outbound Employer Webhooks
- [ ] **Phase 3:** Production Hardening (Redis Bucket4j Rate Limiting, Prometheus + Grafana Observability, Testcontainers Integration Suite)
- [ ] **Phase 4:** Apache Kafka Event Bus + Strangler Fig Microservices Extraction (`core-hiring`, `ai-intelligence`, `notification-realtime`) behind Spring Cloud Gateway