# HireSphere — Enterprise AI-Powered Hiring & ATS Platform
[https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white]
[https://img.shields.io/badge/Spring_Boot-4.1.2-6DB33F?style=for-the-badge&logo=springboot&logoColor=white]
[https://img.shields.io/badge/PostgreSQL-17-4169E1?style=for-the-badge&logo=postgresql&logoColor=white]
[https://img.shields.io/badge/Redis-7-DC382D?style=for-the-badge&logo=redis&logoColor=white]
[https://img.shields.io/badge/React-19-20232A?style=for-the-badge&logo=react&logoColor=61DAFB]
[https://img.shields.io/badge/TypeScript-5-3178C6?style=for-the-badge&logo=typescript&logoColor=white]
[https://img.shields.io/badge/Tailwind_CSS-v4-06B6D4?style=for-the-badge&logo=tailwindcss&logoColor=white]
[https://img.shields.io/badge/Docker-Compose-2496ED?style=for-the-badge&logo=docker&logoColor=white]
[https://img.shields.io/badge/Google_Gemini-AI-8E75B2?style=for-the-badge&logo=googlegemini&logoColor=white]











HireSphere is a full-stack recruitment, screening, live interviewing, and career-readiness platform built as a **Modular Monolith** (Spring Boot 4 / Java 21 / PostgreSQL 17 / Redis 7 + React 19 / TypeScript / Tailwind CSS v4) with clean domain boundaries designed for zero-friction future **Microservices** extraction.

---

## Core Capabilities

### Candidate Portal
- **AI Semantic Job Search & Verified Job Board:** Hybrid vector + keyword ranking (Gemini Embeddings with trigram fallback), server-side pagination, quick filters, and transparent salary bands.
- **Saved Job Alerts:** Custom criteria alerts (keywords, location, work mode, minimum annual CTC) triggered automatically via domain events when matching jobs are published (In-App + Email).
- **Smart ATS Resume Studio & PDF Critic:** 3 print-ready A4 templates (`ClassicTech`, `ModernClean`, `CompactMinimal`), live ATS scorer, and Gemini-powered PDF resume analysis with PII redaction.
- **Interactive AI Mock Interview Room:** 5-question dynamic Gemini interviews with webcam recording, live Web Speech API voice-to-text, question-wise `.webm` video replay, and per-question AI scoring.
- **Timed Skill Assessments & Verified Badges:** Server-graded MCQ assessments that issue Verified Skill Badges visible on Recruiter cards.
- **GitHub Engineering Profile Auto-Sync:** Syncs public repositories, star counts, and top tech stack directly from the GitHub API.
- **Digital Offer E-Sign & Rejection Skill-Gap Insights:** Review and digitally sign official offers in-app (auto-transitioning to `HIRED` with signed PDF copies emailed to both parties), plus constructive skill-gap breakdowns on closed applications.
- **GDPR Personal Data Export:** One-click JSON export of all personal account, profile, application, and alert data.

### Recruiter & Employer Suite
- **ATS Pipeline (Kanban + List View) & Blind Screening:** Drag-and-drop stage transitions, blind-screening toggle, inline PDF resume preview modal, and real-time SSE synchronization across tabs.
- **Recruiter AI Co-Pilot:** AI Job Description Writer (`POST /api/v1/recruiter/ai/job-description`), free instant Inclusive Language & Bias Checker (`POST /api/v1/recruiter/language-check`), Neutral AI Applicant Summary, and Private AI Interview Question Kit.
- **Round 1 Screening OA with Tab-Switch Proctoring:** Per-job MCQ test builder with AI draft generation, server-side grading, browser `visibilitychange` tab-switch tracking, and optional auto-shortlist on pass.
- **Interview Slot Scheduler & Built-in WebRTC Video Room:** Multi-slot proposals, RFC 5545 `.ics` calendar invites, Mailpit notifications, peer-to-peer WebRTC video/screen-share, and a **Live Collaborative Code Pad** with self-hosted **Java 21, Python 3, and JavaScript** sandboxed execution.
- **Structured Interview Scorecards:** Multi-round rubric ratings (Technical Depth, Problem Solving, Communication, Culture Fit) with auto-aggregated hiring signals.
- **Digital Offer Letter Engine:** Server-side Apache PDFBox 3.0.8 formal Offer Letter PDF generation, email attachment delivery, and candidate e-signature verification.
- **Bulk Pipeline Operations, Email Templates & Talent Pool:** Atomic bulk stage transitions, reusable `{{candidateName}}`/`{{jobTitle}}` email templates, candidate tagging, and 1-click re-engagement job invites.
- **Multi-Role Hiring Team (Company RBAC):** Workspace `OWNER`, `HIRING_MANAGER`, and `INTERVIEWER` roles enforced by both a Spring `HandlerInterceptor` (`403 Forbidden`) and a role-aware sidebar.
- **Hiring Analytics:** Interactive 14d/30d application trends, conversion funnel, and CSV exports.

### Enterprise Admin Console
- **Live Feature Flags & Global Announcement Banner:** Database-backed toggles for AI modules and a live cross-portal announcement banner with zero server restarts.
- **Spam & Duplicate Job Guard:** Automated scanning for duplicate openings, scam wording (`registration fee`, `pay to apply`), and missing corporate domains.
- **Trust, Governance & Observability:** Company verification workflow, job moderation, AI quota & circuit-breaker telemetry, Redis Pub/Sub health monitor, audit logs, and email delivery logs.

---

## System Architecture

```mermaid
flowchart TB
    subgraph Clients["Client Layer (React 19 + TypeScript + TanStack Query v5)"]
        C1["Candidate Portal"]
        C2["Recruiter & Interviewer Suite"]
        C3["Admin Governance Console"]
        C4["WebRTC Video + JS Web Worker"]
    end

    subgraph API["Spring Boot 4.1.2 Modular Monolith (Java 21)"]
        SEC["Spring Security (Stateless JWT + Google/GitHub OAuth2 + Workspace RBAC Interceptor)"]
        CORE["Core Hiring Domains (Auth, Jobs, Applications, Offers, Scorecards, Team, Talent Pool)"]
        AI["AI Intelligence Layer (ResilientAiClient: Circuit Breaker, Bulkhead, Cache, Zero-PII Redactor)"]
        RT["Real-Time & Live Room (SSE Notification Hub, WebRTC Signaling, Self-Hosted Java/Python Runner)"]
        ADMIN["Admin & Compliance (Feature Flags, Spam Guard, Audit Logs, GDPR Export)"]
    end

    subgraph Infra["Infrastructure Layer (Docker Compose)"]
        PG[("PostgreSQL 17 (Flyway V1-V37)")]
        RD[("Redis 7 (Pub/Sub + OAuth State)")]
        MP["Mailpit SMTP / Email Testing"]
        GM["Google Gemini API"]
        GH["GitHub & Google OAuth APIs"]
    end

    Clients -->|"REST + SSE + WebRTC Signaling"| SEC
    SEC --> CORE & AI & RT & ADMIN
    CORE & ADMIN --> PG
    RT <-->|"Cluster Fan-out"| RD
    CORE -->|"PDFBox Offer Letters + Alerts"| MP
    AI --> GM
    CORE --> GH
```

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Backend** | Java 21, Spring Boot 4.1.2, Spring Security (Stateless HS256 JWT + OAuth2), Spring Data JPA, Hibernate 7, Flyway |
| **Database & Cache** | PostgreSQL 17, Redis 7 (Pub/Sub SSE fan-out & OAuth CSRF state), Caffeine (AI result cache) |
| **AI & Documents** | Google Gemini API (`StructuredAi`, `gemini-embedding-001`), Apache PDFBox 3.0.8 (Resume extraction & Offer Letter PDF generation), Thymeleaf |
| **Frontend** | React 19, TypeScript (strict), Vite, Tailwind CSS v4, TanStack Query v5, React Router, Sonner, Lucide Icons |
| **Real-Time & Media** | Server-Sent Events (SSE), WebRTC (Google STUN + SDP/ICE signaling), MediaRecorder API, Web Speech API, Sandboxed Web Workers |
| **DevOps & Local Infra** | Docker & Docker Compose (Multi-stage JDK 21 + Python 3 Alpine image), Mailpit (`localhost:8025`) |

---

## Local Quickstart

### Prerequisites
- Docker & Docker Compose
- Node.js 20+ & npm
- Optional: Google Gemini API key, Google/GitHub OAuth2 Client ID & Secret

### 1. Configure Environment (`.env` in backend root)
```env
JWT_SECRET=replace-with-a-strong-32-char-secret
CORS_ALLOWED_ORIGINS=http://localhost:5173
FRONTEND_URL=http://localhost:5173
OAUTH_FRONTEND_CALLBACK_URL=http://localhost:5173/oauth/callback

AI_ENABLED=true
GEMINI_API_KEY=your_gemini_api_key

GOOGLE_CLIENT_ID=your_google_client_id
GOOGLE_CLIENT_SECRET=your_google_client_secret
GITHUB_CLIENT_ID=your_github_client_id
GITHUB_CLIENT_SECRET=your_github_client_secret
```

### 2. Start Backend Infrastructure & API
```bash
docker compose --profile app up -d --build
```
- **API Base URL:** `http://localhost:8082/api/v1`
- **Mailpit Web Inbox:** `http://localhost:8025`
- **PostgreSQL:** `localhost:5432` | **Redis:** `localhost:6379`

### 3. Start Frontend Dev Server
```bash
npm install
npm run dev
```
- **Web App:** `http://localhost:5173`

---

## Engineering Documentation Suite

- `docs/PRD.md` — Product Requirements, Personas, User Journeys & Non-Functional Requirements
- `docs/ARCHITECTURE.md` — Modular Monolith Boundaries, Real-Time SSE/Redis, WebRTC, AI Resilience & Microservices Migration Plan
- `docs/DATABASE_SCHEMA.md` — Entity-Relationship Diagram & Complete Flyway Migration Ledger (`V1`–`V37`)
- `docs/API_REFERENCE.md` — Domain-Grouped REST & SSE Endpoint Reference

---

## Engineering Roadmap (Next Phases)
1. **Hybrid Recommendation Engine:** Personalized Job & Candidate recommendations combining vector similarity, skill overlap, verified badges, and Redis caching.
2. **Production Hardening:** Redis distributed sliding-window rate limiting (Bucket4j), Prometheus + Grafana dashboards, and Testcontainers integration test suite.
3. **Event-Driven Decoupling & Microservices:** Apache Kafka for async embeddings/emails/alerts with Dead-Letter Topics, followed by Strangler Fig extraction into `core-hiring-service`, `ai-intelligence-service`, and `notification-realtime-service` behind Spring Cloud Gateway.


---

## Real Engineering Challenges & Solutions

Building HireSphere surfaced several real-world production issues that shaped the final architecture:

1. **Hibernate 7 `LazyInitializationException` in WebRTC Room Ticket Issuance:**
   - *Problem:* `Interview.slots` is `@OneToMany` (lazy by default). Validating slot expiry (`endsAt + 30m`) inside `InterviewRoomController.issueTicket` without an active transaction caused HTTP 500 crashes when joining live rooms.
   - *Fix:* Scoped `@Transactional(readOnly = true)` around ticket authorization so lazy slot checks execute cleanly within a single read-only session.

2. **Stateless OAuth2 + React 19 StrictMode Double-Exchange:**
   - *Problem:* Spring Security's default `oauth2Login()` relies on `JSESSIONID` cookies, conflicting with stateless JWT SPAs across origins; additionally, React 19 StrictMode double-invokes `useEffect` in dev, consuming one-time OAuth authorization codes twice.
   - *Fix:* Built a stateless Redis-backed CSRF `state` store (`OAuthStateStore` with 5-minute TTL and local fallback), server-to-server `POST /auth/oauth/exchange` (never leaking JWTs in URLs), and a `useRef` idempotency guard on `OAuthCallbackPage`.

3. **Self-Hosted Code Execution Sandbox Replacing Rate-Limited External APIs:**
   - *Problem:* Public third-party code execution APIs rate-limited unauthenticated requests during live WebRTC interviews.
   - *Fix:* Built a dual-layer sandbox — JavaScript runs offline in browser **Web Workers** (3-second infinite-loop kill timer), while Java 21 and Python 3 execute locally inside the container via isolated temporary directories, `-Xmx128m` heap caps, 5-second `Process.waitFor` timeouts, and 16KB output caps.

4. **Multi-Role Company Workspace RBAC Without Polluting Core Services:**
   - *Problem:* Invited `INTERVIEWER` accounts initially bypassed role boundaries on job deletion, stage transitions, and company profile edits.
   - *Fix:* Enforced centralized write-path authorization via `WorkspaceRbacInterceptor` (`HandlerInterceptor` returning `403 Forbidden` on mutating recruiter routes for `INTERVIEWER`), paired with a role-aware React sidebar and automatic email-matched workspace onboarding.

5. **Real-Time UI Sync Across Mixed TanStack Query & Local State Pages:**
   - *Problem:* When candidates digitally signed an offer, SSE updated TanStack Query cards immediately, while older `useEffect`-based recruiter tables stayed stale until reload.
   - *Fix:* Bridged `useRealtimeSync` with a lightweight `hiresphere:realtime-sync` DOM event and Redis Pub/Sub cluster fan-out so open drawers, Kanban boards, and candidate tables update live in `<100ms`.
