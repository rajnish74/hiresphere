# HireSphere — Configuration Reference

Configuration is read from `application.yaml` (defaults), `application-dev.yml` / `application-prod.yml` (profile overlays) and **environment variables** (highest priority). The default profile is `dev`; the Docker image runs with `SPRING_PROFILES_ACTIVE=prod`.

> Never commit real values. Copy `.env.example` → `.env` (git-ignored). In production inject secrets from your platform's secret manager.

## 1. Environment variables

### Core & security
| Variable | Default | Required in prod | Description |
| :--- | :--- | :---: | :--- |
| `SPRING_PROFILES_ACTIVE` | `dev` | ✔ (`prod`) | `prod` enables ECS JSON logs, `ProductionSafetyCheck`, forwarded-header handling and disables Swagger unless `SWAGGER_ENABLED=true` |
| `SERVER_PORT` | `8082` | | HTTP port (container listens on `8080`, mapped to host `8082`) |
| `JWT_SECRET` | dev placeholder | **✔** | HS256 key, **≥ 32 bytes**; startup fails in `prod` if short or default. Generate: `openssl rand -base64 48` |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://localhost:3000` (dev) | ✔ | Comma-separated browser origins |
| `FRONTEND_URL` | `http://localhost:3000` | ✔ | Base URL used in email links |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | empty | first boot | Seeds the first `ADMIN`; use a strong password and rotate after first login |
| `SWAGGER_ENABLED` | `false` | | Enables `/swagger-ui.html` and `/v3/api-docs` outside `dev` |
| `METRICS_TOKEN` | empty | recommended | Password for scraping `/actuator/prometheus` with HTTP Basic (`metrics:<token>`); `ADMIN` JWTs can also read it |
| `APP_SECURITY_PUBLIC_METRICS` | `false` (`true` in `dev` and the local Compose stack) | | Makes `/actuator/prometheus` and `/actuator/metrics` public — local use only |
| `RATE_LIMIT_TRUSTED_PROXY_HOPS` | `0` | | Number of trusted proxies appending to `X-Forwarded-For`. Keep `0` with `server.forward-headers-strategy=native` (prod default) |
| `WEBHOOK_REQUIRE_HTTPS` | `false` (`true` in `prod`) | | Reject `http://` webhook targets |
| `BILLING_ALLOW_TEST_PLAN_UPGRADES` | `true` (`false` in `prod`) | | Allow switching to paid plans without payment (demo/dev only) |

### Database
| Variable | Default | Description |
| :--- | :--- | :--- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/hiresphere` | JDBC URL |
| `DB_USER` / `DB_PASSWORD` | `hire_user` / `hire_pass` | Local defaults — always override in shared environments |

### Redis & Kafka
| Variable | Default | Description |
| :--- | :--- | :--- |
| `APP_REDIS_ENABLED` | `false` | Enables Redis Pub/Sub SSE fan-out. Rate limiting and recommendation caching use Redis whenever a connection is available; without Redis the rate limiter allows all traffic |
| `SPRING_DATA_REDIS_HOST` / `_PORT` | `localhost` / `6379` | Redis location (add `SPRING_DATA_REDIS_PASSWORD` when secured) |
| `APP_KAFKA_ENABLED` | `false` | Enables event publisher/consumer |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Broker list |

### Mail
Two transports are supported. If `BREVO_API_KEY` is set, mail is sent through the Brevo HTTP API (useful on hosts that block outbound SMTP); otherwise Spring Mail/SMTP is used.

| Variable | Default | Description |
| :--- | :--- | :--- |
| `MAIL_ENABLED` | `true` | Set `false` in CI/tests |
| `MAIL_HOST` / `MAIL_PORT` | `localhost` / `1025` | Mailpit in dev; real SMTP in prod |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | empty | SMTP credentials |
| `MAIL_SMTP_AUTH` / `MAIL_STARTTLS` | `false` | Set both `true` for most providers |
| `MAIL_FROM` | `HireSphere <no-reply@hiresphere.local>` | Sender. **With Brevo, use a plain verified email address** (e.g. `no-reply@yourdomain.com`) — the value is sent as the sender email |
| `BREVO_API_KEY` | empty | Enables the Brevo HTTP transport |

### AI (Gemini)
| Variable | Default | Description |
| :--- | :--- | :--- |
| `AI_ENABLED` | `false` | Master switch; when false, deterministic fallbacks are used |
| `GEMINI_API_KEY` | empty | API key (secret) |
| `GEMINI_MODEL` | empty | Model name |
| `GEMINI_BASE_URL` | `https://generativelanguage.googleapis.com/v1beta` | |
| `GEMINI_THINKING_LEVEL` | empty | Optional reasoning level |
| `APP_AI_GEMINI_MAX_OUTPUT_TOKENS` | `2048` | Per-call cap |
| `APP_AI_GEMINI_READ_TIMEOUT` | `30s` | |
| `APP_AI_RESILIENCE_MAX_ATTEMPTS` | `2` | Retries per call |

### Code runner (interview rooms)
| Variable | Default | Description |
| :--- | :--- | :--- |
| `CODE_RUNNER_MODE` | `local` (dev) / `disabled` (prod) | `disabled` refuses execution; `local` runs a restricted child process inside the API container (**development only**); `remote` delegates to an isolated runner |
| `CODE_RUNNER_REMOTE_URL` | empty | Full execute URL of a Piston-compatible runner, e.g. `http://runner:2000/api/v2/execute` (POST `{language, version, files, stdin, run_timeout}` → `{compile?, run{stdout, stderr, code}}`) |

### OAuth & storage
| Variable | Default | Description |
| :--- | :--- | :--- |
| `OAUTH_FRONTEND_CALLBACK_URL` | `http://localhost:5173/oauth/callback` | Where the browser returns after consent |
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | empty | Enable Google sign-in |
| `GITHUB_CLIENT_ID` / `GITHUB_CLIENT_SECRET` | empty | Enable GitHub sign-in |
| `STORAGE_TYPE` | `local` | `local` stores files on disk; `database` stores them in PostgreSQL (`stored_files`) — use it on hosts with ephemeral disks |
| `STORAGE_DIR` | `./uploads/resumes` (container: `/app/uploads/resumes`) | Directory for `local` storage; mount a persistent volume |

## 2. Tunable properties (`application.yaml`)

| Property | Default | Notes |
| :--- | :--- | :--- |
| `app.jwt.access-token-minutes` / `refresh-token-days` / `issuer` | 15 / 7 / `hiresphere` | |
| `app.security.login.max-attempts` / `block-minutes` | 5 / 15 | Account lockout |
| `app.auth-tokens.reset-ttl-minutes` / `verification-ttl-hours` | 30 / 24 | |
| `app.auth-tokens.request-limit` / `request-window-minutes` | 3 / 15 | Email-sending throttle |
| `app.ai.limits.per-user-per-minute` | 10 | |
| `app.ai.limits.per-user-daily-tokens` / `global-daily-tokens` | 50 000 / 1 000 000 | |
| `app.ai.limits.cache-ttl` / `cache-max-entries` | 24h / 500 | Caffeine result cache |
| `app.ai.limits.usage-retention-days` | 90 | |
| `app.ai.resilience.*` | `initial-backoff 500ms`, `max-backoff 4s`, `total-budget 45s`, `failure-threshold 5`, `open-duration 30s`, `max-concurrent 4`, `acquire-timeout 2s` | Retry, circuit breaker, bulkhead |
| `app.kafka.topic` / consumer group | `hiresphere.hiring.events` / `hiresphere-core-group` | |
| `spring.servlet.multipart.max-file-size` / `max-request-size` | 5MB / 6MB | Resume upload |
| `management.endpoints.web.exposure.include` | `health,info,prometheus,metrics` | Restrict in production |
| `spring.lifecycle.timeout-per-shutdown-phase` | 20s | Graceful shutdown |

### Rate-limit policies (code-defined in `RateLimitPolicy`)
Limits use a Redis Lua sliding window shared by all instances; without Redis (or while it is unreachable) each instance enforces the same limits in memory. `AUTH` covers `register`, `login`, `forgot-password`, `reset-password`, `resend-verification` and `mfa/verify-login`. If every user suddenly shares one bucket (everyone gets `429` together), the proxy address is not trusted by Tomcat — set `SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES` to your proxy range (or `RATE_LIMIT_TRUSTED_PROXY_HOPS` if forwarded-header handling is off).

| Policy | Limit / window | Key |
| :--- | :--- | :--- |
| `AUTH` | 10 / 60 s | client IP |
| `AI` | 100 / 60 s | user |
| `CODE_EXEC` | 10 / 60 s | user |
| `WRITE` | 30 / 60 s | user |

### Plan quotas (`SubscriptionPlan`)
Each company has a plan (`FREE`, `PRO`, `ENTERPRISE`) with `maxActiveJobs`, `maxTeamSeats` and `maxMonthlyAiCredits`. **Active-job limits are enforced when publishing a job and seat limits (owner + members) when inviting a member** — HTTP `402` when reached. AI-credit limits are recorded but not yet enforced. In production, switching to a paid plan is refused (`402`) until a payment provider exists, unless `BILLING_ALLOW_TEST_PLAN_UPGRADES=true`.

## 3. Profiles

| Profile | Behaviour |
| :--- | :--- |
| `dev` (default) | SQL logging at DEBUG, request id in log pattern, Swagger on |
| `prod` | ECS JSON logs, Swagger off unless enabled, `ProductionSafetyCheck`, `forward-headers-strategy: native`, CORS origins must be set, code runner `disabled`, webhooks `https`-only, paid-plan self-activation off, metrics private |
| tests | Use `MAIL_ENABLED=false`; integration tests need PostgreSQL (CI service container) |

## 4. Production checklist

- [ ] `JWT_SECRET` ≥ 48 random bytes, stored in a secret manager
- [ ] Unique DB credentials; DB not publicly reachable; TLS to the DB
- [ ] Redis enabled with a password (rate limiting depends on it); Redis/Kafka not exposed publicly
- [ ] Real mail transport with SPF/DKIM; `MAIL_FROM` verified
- [ ] `CORS_ALLOWED_ORIGINS` = exact frontend origins
- [ ] `METRICS_TOKEN` set (and Prometheus configured with `basic_auth`), or Actuator moved to a private network
- [ ] `SWAGGER_ENABLED=false` (or protected)
- [ ] Persistent storage for uploads (`STORAGE_TYPE=database`, a mounted volume, or object storage) with backups
- [ ] Grafana default password changed; Prometheus/Grafana images pinned
- [ ] Reverse proxy overwrites `X-Forwarded-For`, enforces TLS and security headers
- [ ] Code runner left `disabled`, or `CODE_RUNNER_MODE=remote` pointing at an isolated runner
