# Future Roadmap — Courier and Logistics Tracking System

**Status:** Proposed improvements, not implemented. Baseline reviewed 31 December 2026.

## Current baseline
- Layered Java 25 / Spring Boot 4.1.2 REST backend, MySQL 8, 82 implemented operations (81 when AI is disabled), 9 tables, JWT/role and ownership controls.
- Latest recorded regression: 213 passing across 19 suites; no new run implied. Docker Compose and Railway portfolio deployment verified; native Ollama AI demonstrated locally.
- Payments are simulated or CASH lifecycle state changes; no real gateway. Cloud AI disabled. No custom frontend. Single-instance demo, not production SLA or independent security certification.

## Prioritized improvements

| Priority | Proposal | Reason | Acceptance criteria |
|---|---|---|---|
| P0 | GitHub Actions CI | Reproducible build and regression checks | Java 25 wrapper build and isolated MySQL test job; no secrets in logs; checks on pull requests; no automatic cloud deploy without approval. |
| P0 | Versioned Flyway or Liquibase migrations | Replace uncontrolled schema evolution | Baseline existing schema safely; test clean install and upgrading a copy; preserve constraints/lock seed; validate and restore before rollout. |
| P0 | Backup automation and restore drill | Reduce recovery risk | Encrypted scheduled backups with retention; restore a disposable DB, verify table counts and integrity queries; never overwrite valuable data. |
| P1 | Observability and operational security | Diagnose failures and enforce least privilege | Structured sanitized logs, health/readiness, metrics and alerts, trusted proxy configuration, dependency review and rotation policy. |
| P1 | Load and contention testing | Measure performance rather than promise scale | Synthetic workloads on a separate environment; baseline latency/error/throughput; test overlapping agent assignments and warehouse updates; tune only with evidence. |
| P1 | API versioning and contract tests | Protect clients against breaking changes | Decide version strategy, document deprecation and examples, compare OpenAPI, verify compatibility. |
| P2 | Scalable deployment (only if demand warrants) | Single-instance limits | Measure bottlenecks first; design shared rate limiting and observability; validate multi-instance consistency and cost; keep monolith while sufficient. |
| P2 | Optional frontend | Provide a user-facing experience | Approved UX and role-specific customer/staff/agent workflows; no credentials in frontend; API contracts preserved. |
| P2 | Optional real payment integration | Replace client-controlled simulation | Provider sandbox only first, signed webhooks, idempotency, reconciliation, secure refund handling and independent review; simulation stays disabled in production. |
| P2 | Improve AI assistant | Reliability, latency and safety | Authorized read-only tools, evaluation against API truth, prompt/input guardrails, timeouts and concurrency controls; do not expose private data or allow AI mutations. |

## Release discipline
Each improvement requires a separate issue, agreed scope, branch, targeted tests, documentation, security review and rollback plan. Do not start these changes as part of Phase 9. Keep this roadmap editable when priorities or hosting constraints change.

## Known limitations to carry forward
- Cold starts and hosting quota may interrupt the live demo; keep local Docker/native fallback.
- Existing reports prove tested scenarios, not exhaustive concurrency or load guarantees.
- Full database restoration has not yet been exercised; encrypted vault accessibility was verified.
- In-memory rate limits reset on restart and are not shared across instances.
- Hibernate ddl-auto=update and one-time security schema initialization require disciplined operation until migrations exist.
- AI output may be incorrect; validate against authorized deterministic API/data.
