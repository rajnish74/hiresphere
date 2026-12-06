# HireSphere — AI-Powered Hiring & ATS Platform

<p align="left">
  <img src="https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring_Boot-4.1.2-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" alt="Spring Boot 4" />
  <img src="https://img.shields.io/badge/PostgreSQL-17-4169E1?style=for-the-badge&logo=postgresql&logoColor=white" alt="PostgreSQL 17" />
  <img src="https://img.shields.io/badge/Redis-7-DC382D?style=for-the-badge&logo=redis&logoColor=white" alt="Redis 7" />
  <img src="https://img.shields.io/badge/React-19-20232A?style=for-the-badge&logo=react&logoColor=61DAFB" alt="React 19" />
  <img src="https://img.shields.io/badge/TypeScript-5-3178C6?style=for-the-badge&logo=typescript&logoColor=white" alt="TypeScript" />
  <img src="https://img.shields.io/badge/Docker-Compose-2496ED?style=for-the-badge&logo=docker&logoColor=white" alt="Docker" />
  <img src="https://img.shields.io/badge/Google_Gemini-AI-8E75B2?style=for-the-badge&logo=googlegemini&logoColor=white" alt="Gemini AI" />
</p>

**HireSphere** is a full-stack Applicant Tracking System (ATS), screening, live interviewing, and AI career-readiness platform built as a **Modular Monolith** with clean package boundaries designed for zero-friction future **Microservices** extraction.

---

## Platform Highlights

| Portal | Key Capabilities |
| :--- | :--- |
| **Candidate** | Hybrid AI Semantic Job Search, Saved Job Alerts, ATS Resume Studio & PDF Critic, 5-Turn AI Mock Interview (Webcam + Voice-to-Text + Video Replay), Timed Skill Badges, GitHub Auto-Sync, Digital Offer E-Sign, Rejection Skill-Gap Insights, GDPR Data Export |
| **Recruiter & Team** | Kanban/List ATS with Blind Screening, AI JD Writer & Instant Bias Guard, Neutral AI Applicant Summary, Proctored Round 1 OA, Slot Scheduler (`.ics`), Built-in WebRTC Video Room + Self-Hosted Java/Python/JS Code Sandbox, Multi-Round Scorecards, PDFBox Offer Letters, Bulk Templates, Talent Pool Invites, Multi-Role Workspace RBAC (`OWNER`, `HIRING_MANAGER`, `INTERVIEWER`) |
| **Admin Ops** | Company Verification, Live Feature Flags & Global Banner (zero-restart), Automated Spam & Duplicate Job Guard, AI Circuit-Breaker & Quota Telemetry, Redis Pub/Sub Monitor, Audit & Email Logs |

---

## System Architecture

```mermaid
flowchart TB
    subgraph Clients["Frontend (React 19 + TypeScript + TanStack Query v5)"]
        UI["Candidate / Recruiter / Admin Portals + WebRTC & JS Web Worker"]
    end

    subgraph API["Backend (Spring Boot 4.1.2 Modular Monolith — Java 21)"]
        SEC["Spring Security (Stateless JWT + Google/GitHub OAuth2 + Workspace RBAC Interceptor)"]
        CORE["Core Hiring Domains (Jobs, ATS, Offers, Scorecards, Screening OA, Team, Talent Pool)"]
        AI["AI Engine (ResilientAiClient: Circuit Breaker, Bulkhead, Cache, Zero-PII Redactor)"]
        RT["Real-Time Engine (SSE Hub, WebRTC Signaling, Self-Hosted Java/Python Sandbox)"]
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

1. **Hibernate 7 `LazyInitializationException` in Live WebRTC Rooms:** Scoped `@Transactional(readOnly = true)` on ticket issuance so lazy `Interview.slots` expiry validation (`endsAt + 30m`) executes safely within a single session.
2. **Stateless OAuth2 + React 19 StrictMode Double-Exchange:** Replaced cookie-based `oauth2Login` with a Redis-backed 5-minute single-use CSRF `state` store + `POST /auth/oauth/exchange` (zero JWTs in URLs) and a `useRef` guard against StrictMode double-mounting.
3. **Self-Hosted Code Sandbox Replacing Rate-Limited External APIs:** JavaScript executes offline in browser **Web Workers** (3s kill timer); Java 21 & Python 3 run inside isolated container temp directories with `-Xmx128m`, 5s timeouts, and 16KB output caps.
4. **Centralized Company RBAC Without Service Bloat:** Enforced `INTERVIEWER` write restrictions (`403 Forbidden`) in a single `WorkspaceRbacInterceptor`, paired with a role-aware sidebar and automatic email-matched team onboarding.
5. **Real-Time UI Sync Across Mixed State Layers:** Combined Redis Pub/Sub SSE fan-out with TanStack Query invalidation and a `hiresphere:realtime-sync` event bridge for `<100ms` live updates without page refreshes.

---

## Local Quickstart

```bash
# 1. Configure .env (JWT_SECRET, GEMINI_API_KEY, GOOGLE/GITHUB OAuth keys, SWAGGER_ENABLED=true)
cp .env.example .env

# 2. Start PostgreSQL 17, Redis 7, Mailpit, and Spring Boot API
docker compose --profile app up -d --build

# 3. Start React 19 Frontend (in frontend repo)
npm install && npm run dev
```

- **Web App:** `http://localhost:5173`
- **API & Swagger UI:** `http://localhost:8082/swagger-ui.html`
- **Mailpit Email Inbox:** `http://localhost:8025`

---

## Documentation

- [Product Requirements Document (PRD)](docs/PRD.md)
- [System Architecture & Microservices Roadmap](docs/ARCHITECTURE.md)
- [Database Schema & Flyway Ledger (V1–V37)](docs/DATABASE_SCHEMA.md)
- [REST & SSE API Reference](docs/API_REFERENCE.md)