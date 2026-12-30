# Security — Courier and Logistics Tracking System

## Scope and verification status

The Java 25 / Spring Boot 4.1.2 backend has 82 implemented APIs (70 business, 4 authentication, 6 account administration, 1 public tracking, 1 optional Spring AI). The Phase 4 security milestone on 28 December 2026 passed 193 tests; the latest reported local regression suite after AI and deployment-related development passed **213 tests across 19 suites, with zero failures, errors or skipped tests**. Verification covers authentication, account lifecycle, ownership, rollback/concurrency, public tracking privacy and rate limiting, plus the later regression coverage. These are reported local test results, not an independent penetration test or a production security certification.

The first administrator bootstrap and initial password change were manually verified. Local role-based verification passed 10/10 checks, including private access returning 404 for a different customer's resource. Isolated MySQL integration tests exercised ownership rules. Separately, the Railway deployment on 30 December 2026 passed eight targeted endpoint/security smoke checks, cloud administrator login and account administration, and an end-to-end synthetic shipment. Cloud schema initialization verified nine tables, three enforced CHECK constraints and the ACCOUNT_MANAGEMENT lock row. These checks are not exhaustive cloud regression coverage.

## Authentication and credentials

- Stateless REST API; form login, HTTP Basic, session authentication, request cache and Spring Security's default logout are disabled.
- Username/password authentication uses a database-backed account principal and password hashing. Passwords are never returned in response DTOs.
- Password policy: minimum 15 characters for new passwords, maximum 72 UTF-8 bytes for the current password encoder; password confirmation must match.
- JWT uses Spring Security's native resource server and Nimbus JOSE + JWT with HS256 and a separately configured Base64-encoded 32-byte random key for each environment.
- Access token lifetime: 900 seconds. Validate signature, issuer, audience, timestamps and token version. Claims identify the account; authorization is derived from current database account state and linked active profiles.
- Account deactivation, logout, password change and reset invalidate previously issued tokens by incrementing the account token version. Mandatory password change limits access to authentication-management endpoints.
- No refresh-token workflow is implemented in V1.0. Reauthenticate after expiration.
- Bootstrap is disabled by default and must be enabled only for the first administrator; disable and clear bootstrap credentials immediately after successful provisioning. See [Administrator setup](docs/ADMIN_ACCOUNT_SETUP.md) for setup, login, change-password and reset procedures.

## Authorization and data privacy

The HTTP method/path allowlist and controller-level method security enforce roles; service methods enforce ownership and transaction-safe mutation permissions. Unconfigured routes and HTTP methods are denied by default.

| Area | Staff (ADMIN / OPERATIONS_MANAGER) | CUSTOMER | DELIVERY_AGENT |
| --- | --- | --- | --- |
| Accounts and administrator-only actuator information | ADMIN only | No | No |
| Customer profiles | All approved business operations | Own profile; limited update | No |
| Agent profiles | All approved business operations | No | Own profile; limited update/availability |
| Warehouses | All approved business operations | No | No |
| Shipments | All approved operations subject to lifecycle rules | Own shipment reads and eligible cancellation | Assigned shipment reads and restricted status updates |
| Packages | All approved reads | Own shipment packages | Assigned shipment packages; description redacted |
| Payments | Approved operations; HTTP simulation opt-in | Own payment reads and opt-in simulated processing | No |
| Tracking history | All approved reads | Own shipment events | Assigned events; raw location/remarks redacted |

Staff-only shipment listing, searching, assignment, warehouse receipt/dispatch, return operations and cancellation outside approved lifecycle rules are not granted to customers or agents. Delivery agents can confirm pickup, mark out-for-delivery, confirm successful delivery and report failed delivery only when the existing lifecycle permits it. Former agents lose access after reassignment; currently assigned terminal shipment reads are restricted.

Authentication and authorization failures give generic 401/403 responses. Ownership violations for private resources use generic 404 responses where implemented. Business validation and lifecycle constraints continue to apply. Login and security responses use no-store cache controls.

Public tracking: GET /api/public/tracking/{trackingNo} returns tracking number, status, estimated delivery date, status/timestamp milestones and last updated timestamp only. It excludes contact details, addresses, internal IDs, raw remarks and location, payment information and customer/agent identities. Invalid and unknown tracking numbers produce generic 404. Existing tracking IDs use the CLTS-yyyyMMdd-12HEX format; consider increasing the random suffix length for new IDs before a public production rollout while retaining compatibility with existing IDs.

## Optional local AI

The Spring AI integration is optional and uses authorized logistics tools rather than unrestricted database or shell access. Its service-layer access policy remains subject to the existing user's authorization. Enable AI only for the local environment with the approved Ollama model and configuration. Avoid putting confidential data in prompts and treat AI outputs as assistance, not authoritative operational decisions. AI is disabled in the Railway deployment.

## Abuse prevention

- Login: default 10 accepted requests per source IP and 300 globally per fixed one-minute window, applied before authentication and request validation. HTTP 429 includes Retry-After: 60.
- Public tracking: 30 accepted requests per IP and 600 globally per fixed one-minute window. HTTP 429 includes Retry-After: 60.
- The in-memory, synchronized limiters are bounded by their global caps and are appropriate for the current single-instance backend. They reset on restart and may permit a burst near the fixed window boundary.
- Source address comes from the servlet request, not an arbitrary client-provided X-Forwarded-For header. A reverse proxy or multi-instance deployment needs trusted forwarding configuration, shared rate limiting and operational monitoring at the edge.

## Configuration and secrets

| Setting | Local configuration |
| --- | --- |
| COURIER_DB_URL | Defaults to local development MySQL database |
| COURIER_DB_USERNAME / COURIER_DB_PASSWORD | Required environment variables |
| COURIER_JWT_SECRET | Required development key |
| COURIER_TEST_DB_PASSWORD / COURIER_TEST_JWT_SECRET | Required isolated test credentials and signing key |
| COURIER_ADMIN_BOOTSTRAP_ENABLED | Defaults to false |
| COURIER_ADMIN_EMAIL / COURIER_ADMIN_PASSWORD | Temporary bootstrap session variables only |
| COURIER_PAYMENT_SIMULATION_ENABLED | Defaults to false |
| COURIER_LOGIN_RATE_LIMIT_PER_IP / COURIER_LOGIN_RATE_LIMIT_GLOBAL | Default 10 / 300 |

Do not print, commit, upload or distribute actual credentials, JWT secrets or Bearer tokens. Windows user-level environment variables are suitable for local development, not a production secrets vault. Use separately managed credentials, least-privilege database accounts, configured key rotation, and production secrets management. Do not put credentials in source files or Postman exports.

The test profile uses the courier_logistics_test_db database, courier_test user, distinct JWT issuer/audience and a separate JWT key. Administrator bootstrap is disabled in tests. Test-only relaxed limits and opt-in simulation are used for declared integration tests.

Main configuration limits actuator exposure to health and info, conceals health component/details, turns off open-session-in-view, and disables stack traces/internal exception information in generic server error responses. Root health is public; info is administrator-only. Swagger/OpenAPI is configuration-controlled and is enabled for the documented cloud demo. Public access to the API contract does not confer permission to invoke authenticated business operations.

## Payment simulation

PaymentProcessRequest accepts a simulated outcome. The authorized HTTP process endpoint is disabled unless simulation is explicitly enabled. A simulated SUCCESS is **not** proof of real funds transfer. For real payment integrations, replace the client-controlled outcome with provider-verified payment events, signatures, idempotency and reconciliation, and keep simulation disabled in production.

## Current deployment boundaries

The verified Railway configuration uses HTTPS for the public Java service and private internal networking to MySQL, separate deployment secrets, a persistent MySQL volume, and a non-root application container. Administrator bootstrap, payment simulation and AI are disabled in the current cloud configuration. Public tracking uses a synthetic demo shipment. The demonstration is intended for low-volume use, can experience cold starts, and does not represent a production security audit or SLA.

Docker Compose uses its own `DOCKER_`-prefixed configuration inputs, a private `.env` ignored by Git, a separate application database identity and per-environment JWT key. A fresh schema requires the existing security initialization procedure after Hibernate creates tables. The Docker SQL is environment-specific and must not be run unchanged against cloud or native schemas.

Before expanding the publicly reachable portfolio demo into a real production service:

- Use HTTPS/TLS and secure transport at a correctly configured proxy; enforce trusted forwarding.
- Configure shared/distributed rate limits and monitoring for multiple instances.
- Use a dedicated production profile, external secret management, least-privilege database credentials and key rotation. Keep bootstrap and payment simulation disabled.
- Replace Hibernate ddl-auto=update with versioned Flyway/Liquibase migrations and schema validation in production; maintain backups and recovery procedures.
- Disable SQL debug output in production; restrict sensitive logs and add operational auditing appropriate to the deployment.
- Complete a dependency vulnerability review, API documentation and independent security review as appropriate. The passing tests are not a comprehensive security audit.

## Reproduce verification

From the project root using PowerShell with the test environment variables configured:

```powershell
.\mvnw.cmd clean test
```

Latest reported baseline: 213 tests across 19 suites, no failures, errors or skipped tests. Use only the isolated test database and separate test credentials. Do not point tests at the deployed database. Review the generated Surefire reports under `target/surefire-reports/`.
