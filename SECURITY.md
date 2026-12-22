# Security Policy

## Supported versions
HireSphere is pre-1.0. Only the `main` branch receives security fixes.

## Reporting a vulnerability
**Please do not open a public issue.** Use GitHub's *Security → Report a vulnerability* (private advisory) on this repository, or contact the maintainer through the email on their GitHub profile. Include the affected endpoint/component, reproduction steps or a proof of concept, the impact, and a suggested fix if you have one.

| Stage | Target |
| :--- | :--- |
| Acknowledgement | within 3 business days |
| Triage & severity (CVSS) | within 7 days |
| Fix or mitigation | Critical ≤ 14 days · High ≤ 30 days · Medium ≤ 90 days |
| Disclosure | coordinated, after a fix is released |

Good-faith research that avoids privacy violations, data destruction and service disruption will not be pursued legally.

## Scope
**In scope:** this repository's backend code, container image and Compose files.
**Out of scope:** third-party services (Google, GitHub, Gemini, mail providers), social engineering, volumetric denial-of-service.

## Security model (summary)
- **Authentication:** BCrypt passwords; HS256 JWT (15 min) + rotating refresh tokens (hashed, 7 days); optional TOTP 2FA; Google/GitHub OAuth with single-use `state`.
- **Revocation:** per-user `token_version` embedded in JWTs.
- **Authorization:** global roles (`CANDIDATE`, `RECRUITER`, `ADMIN`) + company workspace roles + ownership and tenant checks.
- **Abuse protection:** account lockout, sliding-window rate limits (Redis, with an in-memory fallback) on register, login, password reset, resend-verification, MFA login, AI, write and code-run endpoints, AI quotas, plan quotas (jobs, seats). Client addresses come from the container's trusted-proxy handling, not from client-supplied headers.
- **Data protection:** MFA secrets AES-256-GCM encrypted; reset/verify/backup tokens SHA-256 hashed; PII redaction before LLM calls; secrets only via environment (`.env` is git-ignored).
- **Integrations:** webhook payloads HMAC-SHA256 signed (`X-HireSphere-Signature: t=<ts>,v1=<hex>`); target URLs validated against private/internal address ranges at creation and delivery, `https` required in production, redirects disabled.
- **Operational endpoints:** `/actuator/prometheus` and `/actuator/metrics` require the `ADMIN` role or dedicated Basic credentials; security headers (HSTS, Referrer-Policy, nosniff, frame deny) are sent.
- **Code runner:** disabled by default in production. `remote` mode delegates to an isolated runner; `local` mode (development only) uses a per-run temp directory, stripped environment, source guard and resource limits, and is **not** a security boundary. See [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md#3-production-hardening-checklist).

## Hardening guidance for operators
See [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md#3-production-hardening-checklist) and [docs/CONFIGURATION.md](docs/CONFIGURATION.md#4-production-checklist).

## Secret hygiene
Never commit or archive `.env` or uploaded user files. If a secret is ever exposed, rotate it immediately (Gemini key, OAuth client secrets, mail keys, database password, `JWT_SECRET` — rotating the latter signs every user out), then review logs for misuse. Consider enabling GitHub secret scanning and push protection on the repository.
