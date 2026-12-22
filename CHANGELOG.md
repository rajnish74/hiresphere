# Changelog

All notable changes to this project are documented here. Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) · Versioning: [SemVer](https://semver.org/) (pre-1.0: a minor bump may break).

## [Unreleased]

### Added
- Code-runner modes via `CODE_RUNNER_MODE`: `disabled` (production default), `local` (development, now with `ulimit` CPU/file/memory limits and a stricter source guard) and `remote` (isolated Piston-compatible runner).
- Team-seat quota enforced when inviting members (`402`); paid-plan self-activation can be switched off (`BILLING_ALLOW_TEST_PLAN_UPGRADES`).
- Metrics endpoint access control (`METRICS_TOKEN`, `APP_SECURITY_PUBLIC_METRICS`) and security headers (HSTS, Referrer-Policy).
- In-memory fallback for the rate limiter when Redis is missing or down; `ClientIpResolver` with trusted-proxy hops.
- Rate limits on `reset-password`, `resend-verification` and `mfa/verify-login`.
- Webhook targets validated on create/update (not only at delivery) and `WEBHOOK_REQUIRE_HTTPS`.
- Complete documentation set: README, PRD, architecture, API reference (281 endpoints), database ledger (V1–V57), configuration, deployment, testing, roadmap, security policy, contributing guide.
- Kafka bridge publishing `APPLICATION_SUBMITTED` and `APPLICATION_STATUS_CHANGED` events; per-type consumer counter `hiresphere_kafka_events_by_type_total`.
- Database-backed file storage (`STORAGE_TYPE=database`, migrations V56–V57).
- Brevo HTTP email transport (`BREVO_API_KEY`).
- Applicant email in the recruiter application list.
- Resume parser extracts projects (name, description, tech stack, URL) more reliably and accepts common field aliases.
- Tests for rate limiting, webhook URL validation, tenant isolation, subscription quotas and the code runner.

### Changed
- Rate-limit client address now comes from the socket/container-resolved address; the first `X-Forwarded-For` value is no longer trusted.
- `JobService` receives `SubscriptionService` through constructor injection.
- Brevo sender accepts both `Name <email>` and plain addresses.
- Compose: ports bound to `127.0.0.1`, credentials read from `.env`, Prometheus/Grafana images pinned.
- `OpenApiGroupsConfigTes.java` renamed to `OpenApiGroupsConfigTest.java` so it runs.
- Active-job plan quota is enforced when publishing a job (`402` when the limit is reached).
- Code runner runs with a stripped environment, restricted-API guard, isolated interpreter mode and concurrent output capture.
- `CodeExecutionController` moved to `interviewroom.controller` (endpoint path unchanged).
- CI workflow now provisions Redis and no longer references a frontend directory.

### Fixed
- Redis sliding-window rate limiter now enforces limits (correct MVC handler type, Lua script arguments, decision flag and user/IP scoping).
- Webhook targets are validated by resolved IP address at delivery time; redirects are no longer followed.
- Company "verified" flag in tenant security now maps to the `APPROVED` status.

## [0.0.1-SNAPSHOT] — 2026-12-17
### Added
- Hybrid multi-signal job recommendations with Redis cache and Prometheus counters.
- Apache Kafka 3.9 (KRaft) producer/consumer wiring.
- Prometheus + Grafana provisioning.
- Employer subscriptions (V55), behavioural assessments (V54), work-sample projects (V53), proctoring telemetry (V52), skill-graph ontology (V51).

### Earlier milestones (see docs/ROADMAP.md)
Reference checks (V50), outreach sequences (V49), transcript summaries (V48), career pages & reviews (V47), onboarding (V44–V46), referrals (V43), career coach (V42), webhooks (V41), MFA (V40), team RBAC (V38), talent pool (V37), job alerts/offers/scorecards/OAuth/screening (V29–V33), AI usage & mock interviews (V21–V24), notifications (V19–V20), core ATS (V1–V18).
