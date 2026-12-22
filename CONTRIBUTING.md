# Contributing to HireSphere

Thanks for helping improve HireSphere! This guide keeps contributions fast to review and safe to merge.

## 1. Getting set up
```bash
git clone https://github.com/<your-org>/hiresphere.git && cd hiresphere
cp .env.example .env
docker compose up -d postgres redis mailpit
APP_REDIS_ENABLED=true ./mvnw spring-boot:run     # API on :8082, Swagger on /swagger-ui.html
./mvnw verify                                     # before every PR
```
Requirements: Java 21, Docker, an IDE with Lombok support (enable annotation processing).

## 2. Workflow
1. Open or pick an issue; discuss non-trivial designs first (short ADR in `docs/adr/`).
2. Branch from `main`: `feat/<scope>-<summary>`, `fix/…`, `docs/…`, `chore/…`.
3. Keep PRs small (ideally < 400 changed lines) and focused.
4. Open a PR using the template; CI must be green; at least one review is required.
5. Squash-merge with a Conventional Commit title.

### Commit messages — Conventional Commits
```
<type>(<scope>): <imperative summary>

feat(offer): add approval chain
fix(ratelimit): resolve client IP from trusted proxy header
docs(api): regenerate endpoint catalogue
```
Types: `feat fix docs refactor perf test build ci chore security`. Breaking change: `feat(api)!:` plus a `BREAKING CHANGE:` footer.

## 3. Coding standards
- **Structure:** `controller → service → repository`; no repository access across domains; DTO records at the API boundary — never expose entities.
- **Transactions:** on service methods; `readOnly = true` for queries. Side effects via `@TransactionalEventListener(AFTER_COMMIT)`.
- **Validation:** Bean Validation on request DTOs; business-rule errors via `BadRequestException`, `DuplicateResourceException`, `ResourceNotFoundException`.
- **Security:** every new endpoint needs `@PreAuthorize` (or an explicit entry in `SecurityConfig` if public), ownership/tenant checks and a test. Add `@RateLimit` to anything abuse-prone (auth, AI, writes, uploads, code execution).
- **Outbound HTTP:** user-supplied URLs must go through `WebhookUrlValidator` (or an equivalent allow/deny check) and must not follow redirects.
- **Database:** one Flyway migration per change (`V<next>__desc.sql`); never edit applied ones; add indexes together with the query that needs them.
- **AI features:** build a fact sheet → prompt (in `resources/prompts`) → validate output → deterministic fallback. Treat user text as untrusted (`UntrustedText`) and redact PII.
- **Logging:** SLF4J; no PII, secrets or tokens; use the MDC keys provided.
- **API:** document with `@Operation(summary = …)`; keep the response envelope and error model; follow existing REST naming.
- **Formatting:** 4 spaces; no wildcard imports in new code; Lombok where already used.

## 4. Testing requirements
- New logic → unit tests; new endpoints → at least one authorised and one forbidden/unauthenticated test; new migrations → an integration test that boots the app.
- Security-relevant packages target ≥ 85 % coverage ([docs/TESTING.md](docs/TESTING.md)).
- Never call real external services in tests (use fakes such as `FakeGemini`).
- Test class names must end in `Test` or `IntegrationTest`.

## 5. Documentation
Update docs in the same PR: `docs/API_REFERENCE.md` (new/changed endpoints), `docs/DATABASE_SCHEMA.md` (migration ledger), `docs/CONFIGURATION.md` (new properties), `CHANGELOG.md` (user-visible changes) and `.env.example`.

## 6. Pull-request checklist
- [ ] `./mvnw verify` passes locally
- [ ] Tests added/updated
- [ ] No secrets, PII, uploads or large binaries committed
- [ ] Authorisation and tenant scoping reviewed
- [ ] Migration is additive / backward compatible
- [ ] Docs and changelog updated

## 7. Code of conduct
Be respectful and constructive. Harassment or discrimination is not tolerated; maintainers may remove content and block contributors who violate this.
