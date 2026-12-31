# Courier and Logistics Tracking System

A backend REST API for managing courier operations, from shipment booking and warehouse handling to delivery, payments and public tracking. Built with Java 25, Spring Boot, MySQL and Spring Security; includes an optional local Spring AI assistant powered by Ollama.

## Live demonstration

| Resource | Link |
| --- | --- |
| Interactive API documentation | [Swagger UI](https://courier-logistics-tracking-system-production.up.railway.app/swagger-ui/index.html) |
| Public shipment tracking (synthetic demo) | [CLTS-20261230-50747F83E77B](https://courier-logistics-tracking-system-production.up.railway.app/api/public/tracking/CLTS-20261230-50747F83E77B) |
| OpenAPI specification | [OpenAPI JSON](https://courier-logistics-tracking-system-production.up.railway.app/v3/api-docs) |
| Application health | [Health endpoint](https://courier-logistics-tracking-system-production.up.railway.app/actuator/health) |

The Railway deployment uses a Java container and a private MySQL 8.0 service with persistent storage. The core API and the delivered demo shipment were verified on 30 December 2026. The demo uses synthetic data only and does not require real payments or public administrator credentials.

**Hosting note:** This is a low-traffic demonstration on Railway's trial allocation, not an always-on production SLA. Idle services can sleep; the first request may be slow or return HTTP 502 during startup. Open the health endpoint, allow about a minute for startup, and retry if necessary. Continued eligibility for a recurring free plan has not been verified; availability depends on hosting limits and plan changes. AI is disabled in the cloud and can be demonstrated locally.

## Highlights

- **82 implemented REST endpoints**, including 70 business endpoints, authentication, account administration, public tracking and the optional AI endpoint.
- **213 automated tests passed** across 19 reported suites in the latest local regression run (0 failures, errors or skipped tests).
- **171 Java source files** (148 main and 23 test), backed by nine MySQL tables.
- Transactional shipment lifecycle management, warehouse capacity checks and delivery-agent availability rules.
- JWT authentication with four roles, profile ownership checks and mandatory password changes on initial account access.
- Privacy-limited public tracking with status and timestamp milestones; internal contact, address, payment and identity information is excluded.
- Docker-based local setup, OpenAPI documentation and cloud deployment.

## Technology stack

| Layer | Technology |
| --- | --- |
| Language / framework | Java 25, Spring Boot 4.1.2, Spring Web MVC |
| Persistence | Spring Data JPA, Hibernate ORM, MySQL 8.0 |
| Security | Spring Security 7.1.2, JWT, BCrypt |
| Validation | Jakarta Bean Validation |
| AI | Spring AI 2.0.1, Ollama, Qwen3 1.7B (local, optional) |
| API documentation | Springdoc OpenAPI / Swagger UI |
| Testing | JUnit, Mockito, MySQL integration tests, Postman |
| Build / deployment | Maven Wrapper, Docker, Docker Compose, Railway |
| Monitoring | Spring Boot Actuator |

## Architecture

```mermaid
flowchart TD
    A[REST clients / Swagger / Postman] -->|HTTPS in cloud| B[Spring Security and JWT]
    B --> C[REST controllers and DTO validation]
    C --> D[Services and business rules]
    D --> E[JPA repositories]
    E -->|Private network in cloud| F[(MySQL 8.0)]
    C -. Optional local AI endpoint .-> G[Spring AI]
    G -->|Local model| H[Ollama / Qwen3]
    G -->|Authorized logistics tools| D
```

The application uses a layered, single-service architecture. Controllers handle HTTP contracts, services enforce business rules and transaction boundaries, repositories manage persistence, and DTOs prevent uncontrolled entity exposure. Pessimistic locking is used in concurrency-sensitive operations. This is a backend project; Swagger and Postman are the demonstration interfaces, not a separate frontend.

## API modules

| Module | Endpoints | Purpose |
| --- | ---: | --- |
| Customer | 9 | Profile management, search and account status |
| Delivery Agent | 13 | Profile, availability, vehicle details and rating |
| Warehouse | 14 | Capacity, occupancy and operational status |
| Shipment | 18 | Booking, assignment, lifecycle and cancellation/return |
| Package | 5 | Shipment-linked package information |
| Payment | 6 | Payment records and controlled payment operations |
| Tracking History | 5 | Shipment event history |
| Authentication | 4 | Login, current user, password change and logout |
| Account Administration | 6 | Role-based account provisioning and management |
| Public Tracking | 1 | Privacy-limited, unauthenticated status lookup |
| Spring AI | 1 | Optional, authorized logistics assistant |
| **Total** | **82** | AI endpoint requires the local AI configuration |

## Business workflow

```mermaid
flowchart LR
    A[ORDER_PLACED] --> B[PICKUP_SCHEDULED]
    B --> C[PICKED_UP]
    C --> D[IN_WAREHOUSE]
    D --> E[IN_TRANSIT]
    E --> F[OUT_FOR_DELIVERY]
    F --> G[DELIVERED]
```

The diagram shows the successful demo path; other supported paths include cancellation, return and delivery failure subject to the implemented transition rules. Shipment creation links customer, package, payment and tracking records. The workflow coordinates warehouse occupancy and delivery-agent availability; the verified cash delivery ends with a successful payment and releases the associated operational resources.

### Verified cloud example

| Field | Result |
| --- | --- |
| Route | Bengaluru to Hyderabad |
| Tracking number | `CLTS-20261230-50747F83E77B` |
| Final shipment state | `DELIVERED` |
| Tracking milestones | 7 |
| Payment method / state | `CASH` / `SUCCESS` |
| Recorded amount | INR 225.00 (synthetic demo) |
| Warehouse occupancy after delivery | 0 |
| Delivery agent available after delivery | Yes |

## Security and roles

| Role | Intended access |
| --- | --- |
| ADMIN | Account administration and authorized business operations |
| OPERATIONS_MANAGER | Authorized operational management; no account administration |
| CUSTOMER | Own profile and shipments, subject to ownership and lifecycle rules |
| DELIVERY_AGENT | Own profile and assigned shipments, with restricted status updates |

The application uses stateless JWT authentication, password hashing, token-version revocation, endpoint and method authorization, service-layer ownership checks, rate limiting and public response redaction. Tokens expire after 900 seconds. New accounts must change their temporary password before accessing business operations. No administrator credentials, tokens or keys are distributed in this repository. Swagger describes the API contract; it does not bypass authentication or grant access to protected operations.

Security checks are verified for the tested deployment, not an independent audit or certification. The current architecture is single-instance and uses in-memory rate limits and Hibernate schema updates. A real production rollout should add versioned schema migrations, trusted proxy configuration, centralized monitoring and rate limiting where appropriate, backups, secret rotation and a security review. Payment simulation is disabled in the cloud; no real payment gateway is integrated.

## Getting started locally

Prerequisites: Git, Docker with Docker Compose, and PowerShell for the examples below. For native Maven development or tests, also install Java 25 and MySQL 8.0. Ollama is only required for the optional AI feature.

```powershell
git clone https://github.com/amardeeprana29/courier-logistics-tracking-system.git
cd courier-logistics-tracking-system
Copy-Item .env.example .env
```

Edit the private `.env` using `.env.example` as the template. Set a dedicated database user, unique application and MySQL root passwords, and a separate Base64-encoded 32-byte random JWT signing key. For Compose, the input variables are prefixed with `DOCKER_` (for example `DOCKER_COURIER_DB_PASSWORD`). Keep administrator bootstrap, payment simulation and AI disabled initially. Enable Swagger for the local demonstration if desired. Never commit `.env`.

```powershell
docker compose --env-file .env config --quiet
docker compose --env-file .env up -d --build mysql app
docker compose ps
```

Wait for Spring Boot to start, then open `http://localhost:8081/actuator/health`. On a **fresh** Docker database, after Hibernate creates its tables, apply the existing security schema script once before enabling administrator bootstrap:

```powershell
Get-Content .\docker\mysql\post-schema-init.sql -Raw |
    docker compose exec -T mysql sh -c 'export MYSQL_PWD=$MYSQL_PASSWORD; exec mysql --protocol=TCP -h 127.0.0.1 -u $MYSQL_USER $MYSQL_DATABASE'
```

The SQL file targets the local Docker database; do not run it unchanged against another environment. It adds the account-management lock and role association constraint. Do not rerun the constraint-creation SQL on an already initialized schema.

For initial account provisioning, temporarily set `DOCKER_COURIER_ADMIN_BOOTSTRAP_ENABLED=true`, a unique administrator email and temporary password in the private `.env`, then recreate the application container:

```powershell
docker compose --env-file .env up -d --no-build --no-deps --force-recreate app
```

Verify the administrator was created. Immediately set bootstrap to `false`, clear its email and temporary password from `.env`, and recreate the app again. Login privately with the temporary password, change it with `PATCH /api/auth/change-password`, and log in again. See [Administrator setup](docs/ADMIN_ACCOUNT_SETUP.md) and [Security](SECURITY.md) for the supported account and password workflows. Never use administrative credentials in a public demo.

Local Swagger: http://localhost:8081/swagger-ui/index.html (when enabled).

To stop local containers without removing persisted data:

```powershell
docker compose stop
```

Do not use `docker compose down -v` unless you intentionally want to delete the database volume.

## Testing

The latest local regression report recorded 213 tests across 19 suites, all passing. The cloud smoke tests and end-to-end shipment demonstration were also completed separately. These results describe the verified runs, not a claim that every endpoint has been exhaustively tested in the cloud.

For a native rerun, configure the separate `courier_logistics_test_db` schema, `courier_test` database account, test password and test JWT secret according to `src/test/resources/application-test.properties`. Initialize the required schema constraints and lock row for the test schema, and never point the test profile at development or cloud data. Then run from the project root:

```powershell
.\mvnw.cmd clean test
```

JUnit reports are generated under `target/surefire-reports/`.

## Optional Spring AI demonstration

The local AI integration uses Spring AI and Ollama with `qwen3:1.7b` to query authorized logistics information through application tools. It is separate from the core deterministic shipment workflow. With Ollama installed and running, pull the model:

```powershell
ollama pull qwen3:1.7b
```

For native local execution, configure `COURIER_AI_ENABLED=true`, `COURIER_AI_BASE_URL=http://localhost:11434` and `COURIER_AI_MODEL=qwen3:1.7b`; use the application's normal database and security configuration. For the Compose-based AI mode, use the repository's AI profile and its container-specific configuration. Do not point a container at `localhost` to reach a separate Ollama container. Cloud AI remains disabled to keep the demo resource requirements low; AI responses are not guaranteed to be factually correct and should be interpreted in the context of the authorized application data.

## Repository layout

```text
src/main/java/com/courier/logistics/      Application layers (see package directories)
src/main/resources/                     Application configuration
src/test/java/                          Unit and integration tests
src/test/resources/                     Isolated test configuration
docker/mysql/                           Database initialization SQL
Dockerfile                              Java build/runtime container
compose.yaml                            Local multi-service setup
.env.example                            Environment variable template
pom.xml                                 Maven dependencies and build
```


## Documentation

| Guide | What it covers |
| --- | --- |
| [Complete Project Documentation (PDF)](docs/Courier-Logistics-Project-Documentation.pdf) | Comprehensive technical reference, setup, architecture, all 82 APIs, security, testing, deployment and disaster recovery |
| [Security](SECURITY.md) | Authentication, authorization, configuration and deployment limitations |
| [Administrator setup](docs/ADMIN_ACCOUNT_SETUP.md) | First-time bootstrap, login, password changes and account management |
| [Setup and recovery](docs/SETUP-GUIDE.md) | Native Windows setup, isolated tests, Docker and optional local AI |
| [Architecture](docs/ARCHITECTURE.md) | Layers, entities, relationships, lifecycle and transaction design |
| [API documentation](docs/API-DOCUMENTATION.md) | Endpoint catalogue, roles, request/response guidance and Swagger |
| [Testing](docs/TESTING-GUIDE.md) | Regression tests, targeted verification and database integrity |
| [Deployment](docs/DEPLOYMENT-GUIDE.md) | Docker, Railway, persistence, initialization and operational recovery |
| [Interview demonstration](docs/INTERVIEW-DEMO-GUIDE.md) | Recruiter links, startup checklist and practical demo walkthrough |
| [Future roadmap](docs/FUTURE-ROADMAP.md) | Planned enhancements, current limitations and future production improvements |

## Project Screenshots

The following screenshots provide evidence of the project's architecture, implementation, API functionality, testing and deployment.

| Project Component | Screenshot |
| --- | --- |
| GitHub Repository | [View Screenshot](docs/screenshots/01-github-readme.png) |
| System Architecture | [View Screenshot](docs/screenshots/02-system-architecture.png) |
| Entity Relationship Diagram | [View Screenshot](docs/screenshots/03-er-diagram.png) |
| Swagger API Documentation | [View Screenshot](docs/screenshots/04-swagger-api-modules.png) |
| Live Application Health | [View Screenshot](docs/screenshots/05-live-health.png) |
| Public Shipment Tracking | [View Screenshot](docs/screenshots/06-public-tracking.png) |
| Postman API Demonstration | [View Screenshot](docs/screenshots/07-postman-api-demo.png) |
| MySQL Database | [View Screenshot](docs/screenshots/08-mysql-database.png) |
| Automated Test Results | [View Screenshot](docs/screenshots/09-test-results.png) |
| Docker Images | [View Screenshot](docs/screenshots/10-docker-images.png) |
| Local Spring AI Demonstration | [View Screenshot](docs/screenshots/11-spring-ai-demo.png) |
| Railway Deployment Topology | [View Screenshot](docs/screenshots/12-railway-deployment.png) |

All demonstration assets use synthetic or privacy-redacted data. The hosted application may experience cold-start delays, and the Spring AI assistant is demonstrated locally.


## Postman Collection

- [Postman Collection — 82 APIs](postman/Courier-Logistics.postman_collection.json)
- [Sanitized Environment Template](postman/Courier-Logistics.postman_environment.example.json)

Import both files into Postman. Configure credentials privately and never commit a populated environment.
## Project ownership and limitations

Developed by Amardeep Rana as a Java backend portfolio project. The source, API contract and verified demo illustrate the design and implementation; the demo is not a commercial courier service. No real shipment, personal customer information or payment processing is implied. The current cloud configuration is intended for low-traffic demonstration and may be subject to cold starts, quota exhaustion and plan changes. The core project can still be reproduced locally independently of the hosted demo.
