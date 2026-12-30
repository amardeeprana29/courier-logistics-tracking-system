# Architecture — Courier and Logistics Tracking System

## 1. System context

The Courier and Logistics Tracking System is a backend-only, modular Java application for booking shipments, assigning delivery agents, managing warehouse capacity, recording payments and tracking shipment history. It exposes a REST API to authorized clients and a privacy-limited public shipment tracking API.

The system is a **single deployable Spring Boot application**, not a microservices platform. Swagger UI and Postman are API documentation and testing interfaces, not a separate web frontend. The optional AI assistant uses a local Ollama model and authorized read-only logistics tools.

**Verified project baseline (30 December 2026):** 82 implemented REST endpoints, 148 main Java source files, 23 test Java source files, nine database tables and 213 automated tests across 19 suites passing with zero failures, errors or skipped tests. These are reported project results, not a fresh regression run performed while writing this document.

The diagrams below describe the existing implementation. They are based on the project handover, the saved shipment service and schema evidence, the security documentation, and the committed configuration shared during Phase 8. The ER diagram is a logical model with selected columns, not an exhaustive physical DDL or a database migration.

See the [README](../README.md), [setup and recovery guide](SETUP-GUIDE.md), [security guide](../SECURITY.md) and [administrator setup guide](ADMIN_ACCOUNT_SETUP.md).

## 2. High-level architecture

```mermaid
flowchart TD
    STAFF["Staff: ADMIN / OPERATIONS_MANAGER"]
    CUST["Customer or delivery agent"]
    PUBLIC["Public shipment tracking client"]
    TOOLS["Postman / Swagger UI"]

    STAFF --> HTTP["REST / JSON requests"]
    CUST --> HTTP
    PUBLIC --> HTTP
    TOOLS --> HTTP

    subgraph APP["Single Spring Boot application"]
        direction TB
        SEC["Spring Security filter chain<br/>JWT, rate limits and endpoint rules"]
        CTRL["REST controllers<br/>DTO validation and role checks"]
        SVC["Services<br/>Business rules, ownership and transactions"]
        REPO["Spring Data JPA repositories"]
        ERR["Global exception handling and safe error responses"]
        AI["Optional Spring AI assistant<br/>Request guard and read-only tools"]
        SEC --> CTRL
        CTRL --> SVC
        SVC --> REPO
        CTRL -. "AI endpoint" .-> AI
        AI -->|"Authorized logistics reads"| SVC
        CTRL -. "Application exceptions" .-> ERR
        SVC -. "Business exceptions" .-> ERR
    end

    HTTP --> SEC
    REPO --> DB[("MySQL 8.0")]
    AI -. "Local only" .-> OLLAMA["Ollama / Qwen3 1.7B"]

    classDef core fill:#e8f1fc,stroke:#3b72a8,color:#16314f
    classDef external fill:#eff6ec,stroke:#4a8655,color:#254b2b
    class SEC,CTRL,SVC,REPO,ERR,AI core
    class DB,OLLAMA external
```

The application is organized into layers with clearly separated responsibilities:

| Layer / area | Responsibility |
| --- | --- |
| `controller` | HTTP mappings, request DTOs, Jakarta validation, response status and method authorization |
| `service` | Business decisions, cross-module orchestration, ownership checks, transaction boundaries and DTO mapping |
| `repository` | Spring Data JPA queries, entity lookup, uniqueness/existence checks and row-level lock queries |
| `entity` | JPA persistence model, relationships and database-backed constraints |
| `dto` | Request/response contracts; only permitted fields exposed to clients |
| `enums` | Domain states, roles and other controlled values |
| `security` | Account principal, authentication/authorization policies, token revocation and business-profile security |
| `ai` | Authorized tool calls and request/resource guards |
| `config` | Spring Security, JWT, password encoding, bootstrap, AI and OpenAPI configuration |
| `exception` | Domain exceptions and centralized HTTP error handling |

Base package: `com.courier.logistics`. The project uses Spring Web MVC, Spring Data JPA, Hibernate, MySQL, Jakarta Validation and Lombok. Dependency management and test/build execution use Maven Wrapper.

### Request processing flow

```mermaid
sequenceDiagram
    participant Client as REST client
    participant Sec as Spring Security
    participant Ctrl as Controller / DTO
    participant Svc as Service
    participant Repo as Repository
    participant DB as MySQL
    Client->>Sec: HTTP request and Bearer token when required
    Sec->>Sec: Validate authentication and route permissions
    alt Not authenticated or route not permitted
        Sec-->>Client: 401 or 403
    else Permitted to reach the endpoint
        Sec->>Ctrl: Authorized request
        Ctrl->>Ctrl: Validate request contract
        Ctrl->>Svc: Invoke use case
        Svc->>Svc: Apply business and ownership rules
        Svc->>Repo: Execute query or transactional change
        Repo->>DB: SQL via JPA / Hibernate
        DB-->>Repo: Rows / write outcome
        Repo-->>Svc: Entity or result
        Svc-->>Ctrl: Authorized response DTO
        Ctrl-->>Client: HTTP status and JSON
    end
```

This is the logical request flow, not a method-by-method stack trace. Validation, ownership, conflict and persistence errors can terminate a request earlier. The global exception handling layer returns controlled error responses; raw stack traces and implementation details are not exposed through general server error responses.

The project disables Open Session in View (`spring.jpa.open-in-view=false`). The application maps entities to DTOs within appropriate service/transaction boundaries; it does not depend on lazy association loading during HTTP response serialization.

## 3. Module architecture

```mermaid
flowchart LR
    CUSTOMER["Customer<br/>9 APIs"]
    AGENT["Delivery Agent<br/>13 APIs"]
    WAREHOUSE["Warehouse<br/>14 APIs"]
    SHIPMENT["Shipment<br/>18 APIs"]
    PACKAGE["Package<br/>5 APIs"]
    PAYMENT["Payment<br/>6 APIs"]
    HISTORY["Tracking History<br/>5 APIs"]

    AUTH["Authentication<br/>4 APIs"]
    ACCOUNT["Account Management<br/>6 APIs"]
    TRACK["Public Tracking<br/>1 API"]
    AI["Spring AI<br/>1 API"]

    SHIPMENT -->|"Uses profiles"| CUSTOMER
    SHIPMENT -->|"Assigns resources"| AGENT
    SHIPMENT -->|"Checks capacity"| WAREHOUSE
    SHIPMENT -->|"Creates aggregate"| PACKAGE
    SHIPMENT -->|"Calculates and settles"| PAYMENT
    SHIPMENT -->|"Appends events"| HISTORY
    AUTH -->|"Loads accounts"| ACCOUNT
    ACCOUNT -->|"Optional linked profile"| CUSTOMER
    ACCOUNT -->|"Optional linked profile"| AGENT
    TRACK -->|"Redacted shipment lookup"| SHIPMENT
    TRACK -->|"Public status milestones"| HISTORY
    AI -->|"Authorized read-only tools"| SHIPMENT
    AI -->|"Authorized history lookup"| HISTORY

    classDef center fill:#dceefe,stroke:#3b72a8,color:#173652
    class SHIPMENT center
```

The arrows indicate functional dependencies, not a claim that every module directly calls another module's service. Shipment is the central business aggregate coordinating resources and child records. The seven core business modules provide 70 endpoints; authentication and account management provide 10, public tracking provides one and optional AI provides one.

| Module | Main responsibilities |
| --- | --- |
| Customer | Profile lifecycle, lookup, search, pagination and protection of active shipments |
| Delivery Agent | Profile, vehicle/licence uniqueness, ratings, availability and assignment eligibility |
| Warehouse | Operational status, package/weight capacity and physical occupancy |
| Shipment | Booking, assignment, lifecycle, reassignment, warehouse coordination, cancellation and logical deletion |
| Package | One aggregate package-information record per shipment |
| Payment | One payment record per shipment; controlled simulated payment operations and business settlement |
| Tracking History | Append-only shipment event history and authorized reads |
| Authentication | Login, current account, password change and logout |
| Account Management | Administrator-controlled account creation, activation/deactivation and password reset; optional business profile association |
| Public Tracking | Redacted, rate-limited public shipment status lookup |
| Spring AI | Optional authenticated, authorized read-only logistics assistant |

## 4. Database architecture and entity relationships

The MySQL schema consists of nine tables. The business data model uses Shipment as the central entity. The account model is separate from operational profiles, allowing staff accounts without a customer/agent association.

### 4.1 Entity–relationship diagram

```mermaid
erDiagram
    CUSTOMERS ||--o{ SHIPMENTS : "books"
    DELIVERY_AGENTS ||--o{ SHIPMENTS : "assigned to"
    WAREHOUSES ||--o{ SHIPMENTS : "handles"
    SHIPMENTS ||--o| PACKAGES : "contains aggregate"
    SHIPMENTS ||--o| PAYMENTS : "has payment"
    SHIPMENTS ||--o{ TRACKING_HISTORY : "records"
    CUSTOMERS o|--o| USER_ACCOUNTS : "optional profile"
    DELIVERY_AGENTS o|--o| USER_ACCOUNTS : "optional profile"

    CUSTOMERS {
        bigint id PK
        string name
        string email UK
        string contact UK
        string address
        boolean active
    }
    DELIVERY_AGENTS {
        bigint id PK
        string name
        string email UK
        string contact UK
        string vehicle_number UK
        string vehicle_type
        string license_number UK
        boolean availability_status
        decimal rating
        boolean active
    }
    WAREHOUSES {
        bigint id PK
        string warehouse_name
        string warehouse_code UK
        string email UK
        string contact UK
        string city
        string state
        string pincode
        integer capacity
        decimal capacity_weight
        integer current_occupancy
        decimal current_weight
        string operational_status
        boolean active
    }
    SHIPMENTS {
        bigint id PK
        string tracking_no UK
        bigint customer_id FK
        bigint delivery_agent_id FK
        bigint warehouse_id FK
        string source
        string destination
        decimal weight
        date delivery_date
        string status
        boolean warehouse_occupied
        datetime created_at
        datetime updated_at
    }
    PACKAGES {
        bigint id PK
        bigint shipment_id FK,UK
        string package_type
        integer package_count
        boolean fragile
        decimal length
        decimal width
        decimal height
    }
    PAYMENTS {
        bigint id PK
        bigint shipment_id FK,UK
        decimal amount
        string payment_method
        string payment_status
        string transaction_reference UK
        datetime paid_at
    }
    TRACKING_HISTORY {
        bigint id PK
        bigint shipment_id FK
        string previous_status
        string status
        string location
        string remarks
        datetime event_timestamp
    }
    USER_ACCOUNTS {
        bigint id PK
        string email UK
        string password_hash
        string role
        boolean active
        boolean password_change_required
        integer token_version
        bigint customer_id FK,UK
        bigint delivery_agent_id FK,UK
    }
    SECURITY_LOCKS {
        string lock_name PK
    }
```

**How to read the diagram:** PK = primary key; FK = foreign key; UK = unique key. Column types in the diagram are logical types, not an exhaustive statement of exact MySQL types or lengths. Optional columns such as account-profile references, payment transaction references and warehouse email can be null according to the implemented rules. Shipment also stores sender/receiver details, pickup/delivery addresses and pincodes, lifecycle timestamps, cancellation reason and special instructions; these are omitted from the diagram for readability.

`security_locks` is a standalone coordination table, not a business relationship to shipments or an account. It holds the `ACCOUNT_MANAGEMENT` lock row.

### 4.2 Relationship and ownership constraints

| Relationship | Persistence rule | Application-level invariant |
| --- | --- | --- |
| Customer → Shipment | One-to-many; each shipment references one customer | Customer must be active when booking; ongoing shipment rules protect deactivation. |
| Delivery Agent → Shipment | One-to-many; each shipment references one agent | Many historical shipments are allowed, but at most one ongoing shipment per assigned agent. |
| Warehouse → Shipment | One-to-many; each shipment references one warehouse | Assignment requires a suitable warehouse; actual capacity changes only when receiving/dispatching shipments. |
| Shipment → Package | One-to-one via unique, non-null child `shipment_id` | Successful booking creates exactly one aggregate package record. |
| Shipment → Payment | One-to-one via unique, non-null child `shipment_id` | Successful booking creates exactly one payment record. |
| Shipment → Tracking History | One-to-many via child `shipment_id` | Booking creates the initial event and subsequent lifecycle operations add history. |
| Customer → User Account | Optional one-to-one, unique nullable profile reference | Only a CUSTOMER account links a customer profile; at most one account per customer. |
| Delivery Agent → User Account | Optional one-to-one, unique nullable profile reference | Only a DELIVERY_AGENT account links an agent profile; at most one account per agent. |

The database child foreign-key/unique constraints permit zero or one child row for a shipment structurally; the transactional booking workflow enforces that one package and one payment are actually created. Similarly, a foreign key alone does not compel a parent shipment to have tracking history, so the service creates and preserves the initial event.

Role association is additionally enforced by the `chk_user_account_role_association` database CHECK constraint:

| Role | customer_id | delivery_agent_id |
| --- | --- | --- |
| ADMIN | null | null |
| OPERATIONS_MANAGER | null | null |
| CUSTOMER | Required | null |
| DELIVERY_AGENT | null | Required |

Shipment relations use lazy loading. Shipment's package, payment and tracking history child associations use persist/merge cascade; physical removal/orphan removal is not used as the shipment deletion strategy. Customer, delivery-agent and warehouse references are existing independent entities, not cascaded resource creations. Logical shipment deletion reuses the cancellation business workflow.

The current schema is managed with Hibernate `ddl-auto=update` plus the existing environment-specific post-schema security initialization script. This is suitable for the portfolio demo but not a substitute for versioned schema migrations in a production rollout.

## 5. Shipment domain lifecycle

The following state diagram is based on the saved `ShipmentService.java` transition map and dedicated cancellation logic.

```mermaid
stateDiagram-v2
    [*] --> ORDER_PLACED
    ORDER_PLACED --> PICKUP_SCHEDULED
    PICKUP_SCHEDULED --> PICKED_UP
    PICKED_UP --> IN_WAREHOUSE
    IN_WAREHOUSE --> IN_TRANSIT
    IN_TRANSIT --> OUT_FOR_DELIVERY
    OUT_FOR_DELIVERY --> DELIVERED
    OUT_FOR_DELIVERY --> DELIVERY_FAILED
    DELIVERY_FAILED --> OUT_FOR_DELIVERY: Retry delivery
    DELIVERY_FAILED --> RETURN_IN_TRANSIT
    RETURN_IN_TRANSIT --> RETURNED
    ORDER_PLACED --> CANCELLED: Dedicated cancellation
    PICKUP_SCHEDULED --> CANCELLED: Dedicated cancellation
    DELIVERED --> [*]
    CANCELLED --> [*]
    RETURNED --> [*]
```

`DELIVERED`, `CANCELLED` and `RETURNED` are terminal states. Duplicate status updates, skipped or unsupported transitions and generic status changes to CANCELLED are rejected. The dedicated cancellation operation is permitted only in ORDER_PLACED and PICKUP_SCHEDULED and requires its own validation. A delivery agent can perform only permitted assigned pickup/delivery updates; operational transitions remain subject to staff/role and ownership rules.

### 5.1 Booking as an atomic business operation

```mermaid
sequenceDiagram
    participant C as Authorized client
    participant S as Shipment service
    participant R as JPA repositories
    participant D as MySQL
    C->>S: Booking request via secured controller
    S->>S: Validate delivery date and request
    S->>R: Lock and validate customer, agent, warehouse
    R->>D: Pessimistic row locks in transaction
    D-->>R: Current locked records
    R-->>S: Resource records
    S->>S: Generate tracking number and shipment
    S->>S: Attach package, PENDING payment, initial event
    S->>S: Mark assigned agent unavailable
    S->>R: Save and flush aggregate
    R->>D: Persist shipment and child records
    alt All validations and writes succeed
        D-->>R: Successful persistence
        R-->>S: Saved aggregate
        S-->>C: HTTP 201 with shipment response
    else Validation or persistence fails
        S-->>C: Appropriate error; transaction rolls back
    end
```

Key checks and consequences:

- The selected customer and delivery agent must be active. The agent must be available and have no ongoing shipment.
- The warehouse must be active and operationally OPEN, with sufficient available package-count capacity and weight capacity.
- The immutable, unique tracking number identifies the shipment; internal numeric IDs are used for persistence relationships.
- Shipment begins in ORDER_PLACED and `warehouseOccupied=false`. Booking checks available capacity but does not increment physical warehouse inventory or reserve warehouse capacity for future arrivals.
- Payment amount is calculated by the service; the request cannot freely assign the payable amount.
- Initial tracking history is created in the same business transaction.
- Assigned delivery agent becomes unavailable. If booking fails, its state and the related child records must not be partly committed.

### 5.2 Warehouse occupancy and delivery agent state

| Lifecycle operation | Warehouse effect | Delivery-agent effect |
| --- | --- | --- |
| Booking | Validate current capacity; no physical occupancy update | Assign and mark unavailable |
| Pickup scheduled / picked up | No occupancy increment yet | Remains assigned and unavailable |
| Received at warehouse | Lock warehouse, verify both capacities, add package count and shipment weight, set occupied flag | Remains unavailable |
| Dispatched from warehouse | Lock warehouse, subtract both quantities, set occupied flag false | Remains unavailable |
| Out for delivery / failure / return in transit | No new warehouse occupancy in this lifecycle | Retain assignment and availability false |
| Delivered / cancelled / returned | Terminal state must not leave invalid occupancy | Eligible active agent becomes available if no other ongoing shipment exists |

An assigned warehouse and physical inventory occupancy are different concepts. `warehouseOccupied` records whether the shipment currently consumes the warehouse's actual capacity. The service verifies consistency and prevents negative inventory or capacity overflow. Reassignment and shipment detail changes are also subject to lifecycle eligibility and transaction protection.

## 6. Payment and tracking model

Payment is a domain record accompanying a shipment, not an external payment gateway integration.

The saved shipment service calculates the amount using BigDecimal:

**Amount = INR 50.00 base + INR 30.00 × shipment weight in kg + INR 100.00 if fragile.**

Example: a non-fragile 5 kg shipment is calculated as INR 200.00. This example explains the existing formula; it is not an actual charge or courier tariff.

The application supports payment method/state values including CASH, UPI, CARD, NET_BANKING and PENDING, SUCCESS, FAILED, CANCELLED, REFUNDED.

| Business event | Payment consequence |
| --- | --- |
| Shipment booking | Create payment in PENDING state |
| Delivery confirmation | Accept an already successful payment; CASH with PENDING can be settled to SUCCESS |
| Other unpaid/invalid payment at delivery | Reject delivery completion |
| Cancellation or returned shipment | PENDING/FAILED becomes CANCELLED; SUCCESS becomes REFUNDED; existing terminal payment states are preserved |
| Controlled simulated processing | Available only when explicitly enabled and permitted; does not transfer actual funds |

Payment simulation is disabled in the cloud. A status labeled SUCCESS or REFUNDED is an application-level state only; it does not establish that money was collected or returned by a bank or provider.

Every successful lifecycle transition appends a tracking history event containing its previous/new status, timestamp, location and remarks. Initial history has no previous status. Operational records remain available for authorized reads; public tracking is deliberately redacted. Tracking history is not a generic event-streaming platform.

## 7. Transaction and concurrency design

Concurrent requests can otherwise double-assign an agent, overfill a warehouse, or leave mismatched shipment/payment/history records. The existing implementation combines service-layer guards with database transactions rather than relying solely on UI validation.

```mermaid
flowchart TD
    A["Business mutation request"] --> B["Start transaction"]
    B --> C["Acquire required pessimistic locks"]
    C --> D["Read current entity state and validate invariants"]
    D --> E{"Valid and authorized?"}
    E -- No --> X["Reject and roll back"]
    E -- Yes --> F["Apply aggregate and related resource changes"]
    F --> G["Persist / flush within transaction"]
    G --> H{"Writes and constraints succeed?"}
    H -- No --> X
    H -- Yes --> I["Commit and return response"]
```

The key implementation mechanisms are:

- `@Transactional(isolation = Isolation.READ_COMMITTED)` on shipment mutation workflows, including creation, status updates, reassignment and cancellation. Read-only service transactions are used where appropriate.
- Pessimistic row-lock repository methods, such as `findByIdForUpdate`, for customer, agent, warehouse and shipment records involved in sensitive mutations. Lock acquisition and validation occur in the same transaction.
- Shipment booking locks its selected resources and checks ongoing assignment under those locks. Warehouse arrival/dispatch lock the warehouse before updating inventory. Reassignment operations that touch two agent/warehouse rows use ID ordering in the saved shipment implementation to reduce deadlock risk.
- Account-management operations use the dedicated ACCOUNT_MANAGEMENT coordination lock, with database role/profile constraints as an additional safeguard.
- Unique constraints protect tracking numbers, transaction references, required profile identifiers and one-to-one child records.
- Business policy checks prevent deactivating customers or changing agent availability when ongoing shipment rules prohibit the operation. Warehouse deletion and lifecycle rules protect referenced inventory and shipment data.
- Rollback is important because multiple rows can change in a single use case. A successful mutation must be consistent across related records; an error must not leave an independently committed partial change.

The isolated MySQL regression suite includes cross-module concurrency and transaction rollback verification. This is evidence of tested scenarios, not a claim that deadlocks, contention or all possible concurrency problems are eliminated under production load.

## 8. Security architecture

### 8.1 Authentication and request authorization

```mermaid
flowchart TD
    A["Login: email and password"] --> B["Login rate limit"]
    B --> C["Database-backed authentication and BCrypt verification"]
    C --> D{"Valid active account?"}
    D -- No --> E["Authentication failure"]
    D -- Yes --> F["Issue HS256 JWT: 900-second lifetime"]
    F --> G["Client sends Bearer JWT"]
    G --> H["Verify signature, issuer, audience and expiry"]
    H --> I["Check current account and token version"]
    I --> J{"Mandatory password change?"}
    J -- Yes --> K["Allow only permitted authentication actions"]
    J -- No --> L["Endpoint and method role authorization"]
    L --> M["Service-level ownership and operation checks"]
    M --> N["Authorized request and filtered response DTO"]
```

The account identity and business profile are separate. Spring Security's stateless resource-server configuration verifies the access token; current account state, role/profile checks and token-version validation control whether the token remains usable. Authentication alone does not authorize every business request.

- Passwords are BCrypt hashes stored through the configured delegating encoder; not exposed in response DTOs.
- Keys are separate random Base64-encoded 32-byte values per environment. The JWT is HS256-signed with configured issuer/audience and a 900-second lifetime. No refresh-token flow is implemented.
- Logout, password change, authorized reset and account deactivation invalidate previous tokens through account token version changes.
- Initial administrator bootstrap is disabled during normal operation. New accounts require a password change before ordinary business access.
- Unauthenticated requests to protected endpoints return 401; authenticated but insufficiently authorized requests return 403. Private resource ownership checks may return a generic 404 to avoid resource disclosure.
- Security and application configuration suppress sensitive information in general errors. DTOs limit what each audience sees.

### 8.2 Authorization boundaries

| Role / audience | Intended access |
| --- | --- |
| ADMIN | Authorized operational functions and account administration |
| OPERATIONS_MANAGER | Authorized staff operations; no administrator account-management permissions |
| CUSTOMER | Own profile and authorized own-shipment/package/payment/history reads; eligible own-shipment cancellation and other specifically permitted self-service actions |
| DELIVERY_AGENT | Own profile and authorized assigned-shipment reads, limited allowed status updates; no general customer/account administration |
| Unauthenticated public client | Redacted public tracking and public health; documentation routes only when enabled |

The exact HTTP method/role and DTO contract belongs in API documentation and security configuration; this matrix describes the role boundary rather than granting access beyond actual endpoint rules. Ownership and permission are rechecked in mutation transactions where necessary.

Public tracking is `GET /api/public/tracking/{trackingNo}`. It exposes only the permitted shipment status, timing/milestone and estimated-delivery information. It excludes sender/receiver contact details, addresses, private identity, internal IDs, raw locations/remarks and payment data. Rate limits apply to login and public tracking, with an in-memory single-instance implementation.

Swagger/OpenAPI may expose the API contract when enabled; it does not bypass authorization for protected calls. Public cloud demonstration credentials are not distributed. Follow the full [security guide](../SECURITY.md) for limits, role rules, secret handling and hardening requirements.

## 9. Optional Spring AI architecture

```mermaid
flowchart LR
    U["Authenticated authorized user"] --> E["POST /api/ai/assistant"]
    E --> G["AiRequestGuard<br/>Validation, rate and concurrency limits"]
    G --> S["LogisticsAiService / Spring AI"]
    S <-->|"Prompt and model response"| M["Ollama<br/>qwen3:1.7b"]
    S <-->|"Read-only tool calls"| T["LogisticsAiTools"]
    T --> P["Shipment access policy"]
    P --> D[("Authorized shipment<br/>and tracking data")]
    D --> T
    S --> R["Response or controlled AI failure"]
```

The assistant can look up authorized shipment status and tracking history using read-only tools. It is not given unrestricted database access or business write permissions. Prompt text is not used as the security boundary: account/role and resource ownership authorization remain enforced by the application.

Spring AI 2.0.1 uses Ollama with the small Qwen3 1.7B model. The committed configuration sets model temperature to 0.2, a five-request rate setting (five requests per account per minute in the saved implementation handover), one concurrent AI request and a 120-second HTTP read timeout. Automatic model pulling is disabled; the model must be pulled explicitly. The application maps provider failures and protects local resources.

For native development, the Ollama base URL defaults to `http://localhost:11434`. Compose uses the internal `http://ollama:11434` address and optional AI profile. The AI endpoint is disabled in tests and in the current Railway cloud deployment. The business APIs do not depend on the model. AI output may be incorrect; verify shipment facts through the normal deterministic APIs.

## 10. Deployment topology

### 10.1 Local Docker (optional local AI)

```mermaid
flowchart LR
    C["Windows browser / Postman"]
    C -->|"127.0.0.1:8081"| A
    subgraph NET["Compose project: courier-logistics"]
        A["Spring Boot app<br/>Container port 8080"]
        M[("MySQL 8.0<br/>Private service port 3306")]
        V[("mysql-data volume")]
        O["Optional Ollama<br/>Private port 11434"]
        OV[("ollama-data volume")]
        A -->|"JDBC over private bridge"| M
        M --- V
        A -. "AI profile only" .-> O
        O --- OV
    end
```

The committed Compose definition builds the Java container and waits for MySQL service health before app startup. Private inputs come from an ignored .env; local app exposure is loopback-only. MySQL and Ollama have no published host port in the Compose configuration. Declared service memory limits are 768 MiB for MySQL and 1024 MiB for the app. The optional model volume persists across ordinary container restarts. Native development is separate: app port 8080 and local MySQL port 3306.

### 10.2 Railway hosted portfolio demo

```mermaid
flowchart LR
    C["Recruiter / authorized API client"] -->|"HTTPS"| P["Railway public application domain"]
    P --> A["Single Java app container<br/>Swagger enabled / AI disabled"]
    A -->|"Private JDBC network"| M[("Railway MySQL service")]
    M --- V[("Persistent database volume")]
    S["Deployment environment variables<br/>Private database and JWT secrets"] -. "Configuration" .-> A
```

Railway hosts the app and a private MySQL database with a persistent volume. Administrator bootstrap and payment simulation remain disabled in the current cloud configuration, and AI is demonstrated locally. The cloud service uses separately configured JVM and connection pool limits; these are not the same as the committed Compose defaults. Only the public Java application endpoint is exposed.

The hosted demonstration was verified using a synthetic shipment and targeted security smoke tests. Serverless sleep/cold starts and trial quota or plan changes may affect availability. It is not an always-on production SLA. A recruiter may use the README's public tracking, Swagger and health links without receiving an administrator token or password.

## 11. Architectural trade-offs and future production hardening

| Current design choice | Benefit now | Production-scale consideration |
| --- | --- | --- |
| Modular single application | Simple deployment, coherent transactions and portfolio reproducibility | Split services only if real workloads or independent scaling require it |
| Spring Data JPA and MySQL | Strong relational constraints and transactional consistency | Review indexes, query plans, connection limits and schema migration strategy |
| Row-level locks for critical writes | Protect cross-module invariants under concurrent operations | Monitor contention, deadlocks and transaction durations |
| DTOs and service authorization | Explicit response contract and privacy control | Continue access-policy audits and security testing |
| In-memory rate limits | Simple single-instance protection | Shared/distributed limits and trusted proxy handling for multiple instances |
| Hibernate schema updates | Easy local development and setup | Versioned migrations, validation, backups and tested recovery |
| Optional local LLM | Demonstrate controlled AI tool use without mandatory external API cost | Benchmark resource needs, evaluate output quality and privacy before enabling in production |
| Payment simulation | Demonstrate lifecycle without financial integration | Provider-verified payments, signatures, idempotency and reconciliation for real funds |

The project deliberately avoids unrelated infrastructure or new business features. No claims are made about microservices, Kafka, Redis, Kubernetes, real payment processing, high-load benchmarks or independent security certification.

## 12. How to explain the architecture in an interview

1. Identify the system as a Java/Spring Boot backend-only REST application with a layered modular architecture.
2. Explain the central shipment aggregate and the seven core modules. Show the ER diagram and explain why one shipment has one package aggregate, one payment and many tracking events.
3. Walk through booking and the normal state lifecycle; emphasize that warehouse assignment is not actual occupancy.
4. Explain why a transaction and pessimistic locks are needed for one ongoing shipment per agent and consistent inventory.
5. Describe JWT authentication, role checks, ownership checks, first-password change, token revocation and redacted public tracking.
6. Show how Docker Compose separates the app and MySQL, and how Railway exposes only the application service.
7. Explain that AI is an optional, authorized, read-only assistant running locally, not a dependency for deterministic business logic.
8. Discuss the verified automated regression results and candidly identify the production-hardening limitations.

Use only synthetic data and private authorization during demonstrations. See the remaining API, testing, deployment and interview-demo guides for practical execution commands.
