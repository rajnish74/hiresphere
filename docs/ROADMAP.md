# HireSphere — Roadmap

Legend: ✅ shipped · 🚧 in progress · 🎯 planned. Effort: S ≤ 2 d · M 3–5 d · L 1–2 wk · XL > 2 wk.

## Shipped

| Phase | Highlights | Migrations |
| :--- | :--- | :--- |
| Foundation | Auth, profiles, jobs, applications, admin, notifications, email | V1–V20 |
| AI & interviews | Usage quotas, interviews/messages, mock interviews, embeddings, skill assessments, media, AI settings, screening, OAuth, scorecards, offers, alerts, feature flags, GitHub, templates, talent pool, team RBAC | V21–V39 |
| Security & integrations | MFA, webhooks | V40–V41 |
| Candidate AI & growth | Career coach, referrals, onboarding | V42–V46 |
| Employer brand & assessment depth | Career pages/reviews, transcript summary, outreach, references, skill graph, proctoring, work-sample, behavioural | V47–V54 |
| Scale foundations | Subscriptions, hybrid recommendations, Kafka, Prometheus/Grafana | V55 + infra |
| Reliability & hardening | Working Redis rate limiter with in-memory fallback and trusted client-IP handling, SSRF-safe webhooks (create + delivery, https in prod), code runner modes (`disabled` / `local` / `remote` isolated), active-job and team-seat quota enforcement, paid-plan gating, private metrics endpoint, security headers, Kafka bridge for application events, database-backed file storage, Brevo email transport, richer resume-project extraction | V56–V57 |

## M1 — Isolation & hardening 🎯

| Item | Effort |
| :--- | :---: |
| Ship a ready-made isolated runner service (Compose profile / Helm) for `CODE_RUNNER_MODE=remote` | M |
| Separate management port for Actuator; add a Content-Security-Policy | S |
| Redis password support in the Compose stack; pin the remaining image tags (Mailpit, Kafka, Redis) | S |
| Authorization-matrix and tenant-isolation integration suites | M |
| DNS-pinning for webhook delivery (close the resolve-then-connect window) | M |

## M2 — Monetisation 🎯

| Item | Effort |
| :--- | :---: |
| AI-credit quota enforcement | M |
| Razorpay/Stripe checkout, webhooks, invoices, GST, dunning | L |
| Usage metering UI/API; plan-based feature gating | M |
| Trial & downgrade rules | S |

## M3 — Reliability & scale 🎯

| Item | Effort |
| :--- | :---: |
| Transactional outbox → webhooks/notifications/Kafka consumers; stream job, interview and offer events | L |
| Object storage (S3/MinIO) implementation of `FileStorageService` | M |
| ShedLock for schedulers | S |
| `pgvector` for semantic search; query/index tuning | M |
| TURN server + optional recording with consent | M |
| OpenTelemetry tracing, Alertmanager rules, SLO dashboards | M |

## M4 — Growth & enterprise 🎯

| Item | Effort |
| :--- | :---: |
| Google/Microsoft calendar sync | L |
| Public API keys + SDKs; expanded webhook events | L |
| SSO (SAML/OIDC) + SCIM provisioning | XL |
| Bias / adverse-impact dashboard, anonymised screening mode | L |
| Structured interview plans & calibration reports | L |
| Offer approval workflows, e-sign audit trail | M |
| DPDP/GDPR erasure & retention automation | M |
| Notifications: web push, WhatsApp/SMS, digests | M |
| i18n (Hindi/Punjabi), accessibility audit | L |
| Job syndication (XML feeds, Google for Jobs JSON-LD), custom career domains | M |

## Backlog / ideas
Salary-negotiation assistant · interview scheduling polls · sourcing browser extension · analytics warehouse export · mobile apps · marketplace for assessment content.

## Prioritisation rule
Security & data integrity > revenue-enabling work > reliability > differentiating features. Re-score quarterly using RICE (Reach × Impact × Confidence ÷ Effort).
