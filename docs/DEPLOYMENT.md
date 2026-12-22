# HireSphere — Deployment & Operations Guide

## 1. Local stack (Docker Compose)

| Service | Image | Ports (host) | Purpose |
| :--- | :--- | :--- | :--- |
| `postgres` | `postgres:17` | 5432 | Primary database (volume `pgdata`) |
| `redis` | `redis:7-alpine` | 6379 | Pub/Sub, caches, rate limiting |
| `kafka` | `apache/kafka:3.9.0` (KRaft) | 9092 | Event streaming (advertises `kafka:9092` — Docker network only) |
| `mailpit` | `axllent/mailpit` | 1025 / 8025 | SMTP sink + web UI |
| `prometheus` | `prom/prometheus:v2.55.1` | 9090 | Scrapes `app:8080/actuator/prometheus` every 5 s |
| `grafana` | `grafana/grafana:11.3.0` | 3001 | Provisioned dashboard |
| `app` *(profile `app`)* | built from `Dockerfile` | 8082→8080 | Spring Boot API (volume `uploads`) |

All published ports are bound to `127.0.0.1`; database credentials, the Grafana password and the feature switches below come from `.env` (with local defaults).

```bash
cp .env.example .env && $EDITOR .env       # set JWT_SECRET at minimum
docker compose up -d postgres redis mailpit              # dependencies only
docker compose --profile app up -d --build               # + API
docker compose logs -f app
docker compose down            # keep data
docker compose down -v         # destroy data volumes
```

## 2. Image build
`Dockerfile` is multi-stage: JDK 21 build with a Maven cache mount → JDK 21 runtime (Alpine) with **Python 3** (used by the interview code runner), non-root user `app`, `HEALTHCHECK` on `/actuator/health`, and container-aware JVM flags (`-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError`).

Recommended improvements: layered jar / `jlink` for size, pinned base-image digests, signed images, and moving code execution into its own minimal image/service.

## 3. Production hardening checklist

| Area | Action |
| :--- | :--- |
| Secrets | Inject via a secret manager (platform secrets, Vault, cloud SM). Never bake `.env` into images or archives. |
| Network | Only the reverse proxy is public. Keep Postgres, Redis, Kafka, Prometheus and Grafana on private networks. Bind published ports to `127.0.0.1` unless needed. |
| TLS & headers | Terminate TLS at the proxy; enable HSTS; make the proxy **overwrite** (not append) `X-Forwarded-For`; add `X-Content-Type-Options`, `Referrer-Policy` and a CSP. |
| Management endpoints | `/actuator/prometheus` and `/actuator/metrics` are private by default. Set `METRICS_TOKEN` and give Prometheus `basic_auth` (user `metrics`) — the local Compose stack sets `APP_SECURITY_PUBLIC_METRICS=true` for convenience and must not be copied to a shared host. Keep Swagger disabled unless needed. |
| Database | Managed PostgreSQL 17, automated backups + PITR, least-privilege user, pool size × replicas below `max_connections`. |
| Redis | Password/TLS. It backs shared rate limiting; if it is unavailable each instance falls back to in-memory limits, so limits stay on but are no longer shared. |
| Kafka | ≥ 3 brokers, replication factor 3, `min.insync.replicas=2`, auto-create topics off, SASL/TLS. |
| Mail | Real provider with SPF/DKIM/DMARC; remove Mailpit from production. Use `BREVO_API_KEY` where SMTP egress is blocked. |
| Storage | Use `STORAGE_TYPE=database`, a persistent volume, or object storage — never ephemeral container disk. Required for more than one replica. |
| Code runner | Production default is `CODE_RUNNER_MODE=disabled`. To offer live coding, run an isolated Piston-compatible runner (separate container/host, no network, no application secrets, resource limits) and set `CODE_RUNNER_MODE=remote` + `CODE_RUNNER_REMOTE_URL`. Use `local` mode for development only. |
| Billing | Keep `BILLING_ALLOW_TEST_PLAN_UPGRADES=false` until a payment provider is integrated. |
| Proxy / client IP | Behind a PaaS or load balancer the container resolves the client address from trusted proxies (`server.forward-headers-strategy=native`). If all users share one rate-limit bucket, trust your proxy range via `SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES`. |
| Scheduling | Add scheduler locking (e.g. ShedLock) before running multiple replicas. |
| Images | Pin `prometheus`, `grafana`, `postgres`, `redis` tags; scan with Trivy; run as non-root with a read-only root filesystem where possible. |
| Credentials | Change every default (`hire_user/hire_pass`, Grafana `admin/admin`). |

## 4. Kubernetes sketch

```yaml
containers:
  - name: api
    image: registry.example.com/hiresphere:<git-sha>
    ports: [{containerPort: 8080}]
    envFrom: [{secretRef: {name: hiresphere-secrets}}, {configMapRef: {name: hiresphere-config}}]
    readinessProbe: {httpGet: {path: /actuator/health/readiness, port: 8080}, periodSeconds: 5}
    livenessProbe:  {httpGet: {path: /actuator/health/liveness,  port: 8080}, initialDelaySeconds: 40}
    resources: {requests: {cpu: 500m, memory: 768Mi}, limits: {memory: 1536Mi}}
terminationGracePeriodSeconds: 30   # app drains for up to 20 s
```
Add an HPA, a PodDisruptionBudget, and let Flyway migrate on startup (it takes a DB lock, so one pod migrates at a time).

## 5. CI/CD
The workflow in `.github/workflows/ci.yml` runs the backend build and tests against PostgreSQL and Redis service containers. Suggested additions: JaCoCo coverage gate, CodeQL, dependency review, Trivy image scan, image push (tag = git SHA + semver), staging deploy with smoke test, manual approval for production.

Release tagging: `vMAJOR.MINOR.PATCH`; update [CHANGELOG.md](../CHANGELOG.md); generate release notes from Conventional Commits.

## 6. Operations runbook

| Scenario | Diagnosis | Action |
| :--- | :--- | :--- |
| App won't start: `JWT_SECRET must be at least 32 bytes` | `ProductionSafetyCheck` | Set a strong `JWT_SECRET` |
| `Schema-validation: missing column/table` | Entity ahead of DB | Confirm migrations applied (`flyway_schema_history`); never use `ddl-auto=update` |
| `FlywayException: Validate failed` | Applied migration edited | Revert the edit; add a new migration |
| Emails not arriving | `email_log` table, provider dashboard, Mailpit in dev | Check `MAIL_*`, `MAIL_ENABLED`, `BREVO_API_KEY`; with Brevo make sure `MAIL_FROM` is a plain verified address |
| Uploaded files disappear after redeploy | Ephemeral disk with `STORAGE_TYPE=local` | Switch to `STORAGE_TYPE=database` or mount a persistent volume |
| AI features return template text | AI disabled / open breaker / quota | `GET /api/v1/admin/ai/health` and `/status`; check `AI_ENABLED`, key, `ai.circuit.state`, daily token budget |
| `429` for every user at once | Proxy not trusted, so all users share one client address | Set `SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES` (or `RATE_LIMIT_TRUSTED_PROXY_HOPS`) |
| Limits differ between instances | Redis unavailable (in-memory fallback active) | Check Redis connectivity; look for "Redis rate limiter unavailable" warnings |
| `Code execution is disabled on this server` | `CODE_RUNNER_MODE=disabled` (production default) | Configure `remote` mode with an isolated runner |
| `/actuator/prometheus` returns 401/403 | Metrics are private | Give Prometheus `basic_auth` (`metrics` / `METRICS_TOKEN`) or use an ADMIN token |
| `402` when switching plan | Paid plans need payment | Contact support / enable payments; or set `BILLING_ALLOW_TEST_PLAN_UPGRADES=true` for demos |
| SSE notifications stop in a cluster | Redis disabled | Set `APP_REDIS_ENABLED=true` |
| Kafka errors at boot | Broker unreachable | Set `APP_KAFKA_ENABLED=false` or fix `SPRING_KAFKA_BOOTSTRAP_SERVERS` |
| Webhook deliveries failing | `webhook_deliveries.error_message` | "Blocked by SSRF policy" means the target resolves to a private address; otherwise fix the receiver and retry via the API |
| `402` when publishing a job or inviting a member | Plan active-job or seat limit | Close a job / remove a member or upgrade the plan |
| High latency | Grafana p95 panel, HikariCP pending, slow query log | Add indexes, tune pool, scale replicas |

## 7. Backup & recovery
- **PostgreSQL:** nightly `pg_dump -Fc` + WAL archiving/PITR on managed services; test restores monthly. Targets: RPO ≤ 15 min, RTO ≤ 1 h. With `STORAGE_TYPE=database`, uploads are included in these backups.
- **Uploads (local storage):** volume snapshots or object-storage versioning; they contain resumes (PII) — encrypt at rest.
- **Redis/Kafka:** rebuildable (cache/streams); no backup required today.
- **Config/secrets:** versioned in the secret manager.

## 8. Monitoring & alerting (suggested)
`up{job="hiresphere-api"} == 0` for 5 m · p95 `http_server_requests_seconds` > 1 s for 10 m · 5xx ratio > 2 % · AI circuit open > 10 m · HikariCP pending > 0 for 5 m · JVM heap > 85 % · rate-limiter error logs · webhook failure ratio.
