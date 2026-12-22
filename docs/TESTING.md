# HireSphere — Testing Strategy

## 1. Current state

| Metric | Value |
| :--- | :--- |
| Test source files | 170 (`src/test/java`) |
| Packages with tests | 20 of 53 — `admin, ai, application, auth, candidate, common, config, interviewroom, job, match, notification, publicapi, ratelimit, recruiter, skill, subscription, summary, tenant, user, webhook` |
| Strongest areas | `ai` (45 files), `job`, `notification`, `candidate`, `match`, `config` |
| Security-focused suites | `RateLimitSecurityTest` (incl. in-memory fallback, trusted-proxy hops), `ClientIpResolverTest`, `LocalSlidingWindowLimiterTest`, `MetricsAccessFilterTest`, `WebhookUrlValidatorTest`, `TenantGuardTest`, `SubscriptionQuotaTest` (jobs + seats), `CodeExecutionSecurityTest` (source guard, limits wrapper, modes) |
| Next to cover | `oauth, team, offer, onboarding, outreach, proctoring, skillgraph, recommendation, referral, reference, interview, realtime, events, media, messaging, mockinterview, assessment, behavioral, brand, bulkops, compliance, feedback, github, jobalert, platform, resumescan, scorecard, screening, semantic, talentpool, worksample, analytics, observability` |

## 2. Running tests

```bash
./mvnw test                                  # unit + Spring slice tests
./mvnw verify                                # + integration tests
./mvnw -Dtest=RateLimitSecurityTest test     # one class
MAIL_ENABLED=false ./mvnw verify             # as CI does
```
Integration tests need PostgreSQL at `localhost:5432` (`hiresphere` / `hire_user` / `hire_pass`) and, for rate-limit scenarios, Redis — run `docker compose up -d postgres redis`. Prefer **Testcontainers** so contributors need only Docker. Reports: `target/surefire-reports/`.

## 3. Pyramid & conventions

| Layer | Tooling | Guidance |
| :--- | :--- | :--- |
| Unit | JUnit 5, Mockito, AssertJ | Pure logic: match calculator, validators, state machines, policies. No Spring context. Name `XxxTest`. |
| Slice | `@DataJpaTest`, `@WebMvcTest` | Repositories against real PostgreSQL; controllers with `spring-security-test`. |
| Integration | `@SpringBootTest` + Testcontainers (Postgres, Redis, Kafka) | End-to-end flows including Flyway. Name `XxxIntegrationTest`. |
| Contract | OpenAPI snapshot / Pact (recommended) | Fail the PR on unintended API changes. |
| Security | Dedicated suites | Treat failures as release blockers. |
| AI | `FakeGemini`, golden sets (`ResumeSkillGoldenCheck`) | Never call the real LLM in CI. |

Conventions: Arrange-Act-Assert; one behaviour per test; descriptive names; deterministic time via `Clock`; no sleeps (use Awaitility or the `Sleeper` abstraction). Test files must end in `Test` (or `IntegrationTest`) so Surefire/Failsafe pick them up.

## 4. Priority backlog

| # | Suite | Must prove |
| :--- | :--- | :--- |
| 1 | `RateLimitInterceptorIT` (Redis container) | 11th login/min → `429` + `Retry-After` end to end; limits shared across instances; Redis outage falls back to in-memory limits |
| 2 | `TenantIsolationIT` | Recruiter A receives 403/404 for every `/recruiter/**` resource belonging to company B (parameterised over endpoints that take an id) |
| 3 | `AuthorizationMatrixIT` | Table-driven endpoint × role → expected status |
| 4 | `WebhookDeliveryIT` | Signature format `t=,v1=`; blocked targets are marked failed; redirects not followed; retry schedule |
| 5 | `OAuthFlowTest` | State single-use/expiry, replay, email-linking rules, admin blocked |
| 6 | `OfferServiceTest` | Accept → application `HIRED`; double-accept; expired offers |
| 7 | `QuotaIntegrationTest` | Publishing beyond the plan limit and inviting beyond the seat limit return `402`; closing a job / removing a member frees a slot; AI quota once implemented |
| 8 | `CodeRunnerIT` | Output cap, timeout, no inherited environment; `remote` mode against a stub runner (success, compile error, timeout, runner down) |
| 9 | `MfaFlowIT` | Challenge expiry, backup-code single use, replay of a TOTP step |

## 5. Quality gates (CI)

| Gate | Threshold |
| :--- | :--- |
| Build + all tests | must pass |
| Line coverage (JaCoCo) | ≥ 70 % overall; ≥ 85 % on `auth`, `ratelimit`, `tenant`, `webhook`, `oauth` |
| Mutation score on security packages (PIT) | ≥ 60 % (nightly) |
| Static analysis | CodeQL + SpotBugs/Error Prone: no new high findings |
| Dependency review / Trivy | no new Critical/High CVEs |
| Flyway | migrations apply on an empty DB **and** on the previous release snapshot |

## 6. Performance & resilience testing
- **Load:** k6 or Gatling for job search, recommendations (cold/warm cache), apply, notification stream; baseline 100 RPS with p95 < 300 ms.
- **Chaos-lite:** stop Redis (limiter behaviour), Kafka (publishing must not fail requests), Gemini (fallbacks) and Postgres failover.
- **Soak:** 2 h run watching heap, Hikari pool and SSE emitter count.

## 7. Test data
Seed an admin through `ADMIN_EMAIL` / `ADMIN_PASSWORD`; create other users via the API or Swagger. Consider a `dev`-only seeder (companies, jobs, candidates) behind `app.seed.enabled`.
