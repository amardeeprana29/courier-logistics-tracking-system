# Interview Demo Guide — Courier and Logistics Tracking System

A standalone practical runbook for demonstrating the Java backend to a recruiter, technical interviewer or portfolio reviewer. Follow it even after a month away from the project.

The procedures use the committed configuration, source-verified APIs, sanitized Postman collection and previously verified project results. The cloud demonstration and local regression results are historical verification from 30 December 2026, not newly executed tests or a guarantee of current hosting availability. All demonstrations must use synthetic data and authorized local accounts.

**Repository:** [courier-logistics-tracking-system](https://github.com/amardeeprana29/courier-logistics-tracking-system)

**Related guides:** [README](../README.md), [Architecture](ARCHITECTURE.md), [Setup and recovery](SETUP-GUIDE.md), [Administrator accounts](ADMIN_ACCOUNT_SETUP.md), [Security](../SECURITY.md), [API reference](API-DOCUMENTATION.md), [Testing](TESTING-GUIDE.md), [Deployment](DEPLOYMENT-GUIDE.md).

## 1. What this project demonstrates

The Courier and Logistics Tracking System is a backend-only REST application for managing customers, delivery agents, warehouses, shipments, packages, payments and tracking history. It connects these business modules through transactional shipment operations and protects them using JWT authentication and role/ownership-based authorization. The public tracking endpoint exposes a privacy-safe view without requiring authentication.

| Item | Verified project baseline |
|---|---|
| Stack | Java 25, Spring Boot 4.1.2, Spring Web MVC, Spring Data JPA, Hibernate, MySQL 8, Spring Security/JWT |
| Additional tools | JUnit, Mockito, Springdoc OpenAPI/Swagger, Spring AI, Ollama, Maven Wrapper, Docker/Compose, Railway, Git and Postman |
| REST API operations | 82 implemented (70 business, 4 authentication, 6 account administration, 1 public tracking, 1 optional AI) |
| Java source files | 148 main and 23 test |
| Database tables | 9 |
| Automated regression | 213 tests across 19 suites, 0 failures/errors/skipped in the latest recorded local run |
| Runtime | Single deployable backend application; no custom frontend |
| Hosted demonstration | Java service, private MySQL with persistent storage, HTTPS public API |
| Optional AI | Spring AI + local Ollama qwen3:1.7b, authorized read-only logistics tools; disabled in cloud |
| Payments | Local simulation or CASH lifecycle; no real payment gateway |

When AI is disabled there are 81 application controller mappings; Actuator and Swagger infrastructure are not counted in the 82 implemented operations. Do not describe this as a microservices system, commercial courier service, real payment integration or independently certified production system.

### 1.1 Short project introduction (30–45 seconds)

> I developed a backend-focused Courier and Logistics Tracking System using Java and Spring Boot. It manages shipment booking, warehouse capacity, delivery-agent availability, package information, payment states and tracking history. The most important part is that shipment transitions enforce business rules and update related records transactionally. I implemented Spring Security with JWT, four roles and ownership checks, plus public tracking that exposes only safe shipment information. I documented the REST APIs using Swagger and tested the application with JUnit, Mockito and MySQL integration tests. I containerized it using Docker and deployed a small demonstration on Railway. The optional Spring AI assistant runs locally with Ollama and accesses authorized shipment information through read-only tools.

Use your own words; do not memorize sentences without understanding the implementation.

## 2. Links to share with recruiters

Share the GitHub repository as the primary link. The other two most useful links are Swagger and public tracking. The hosted demonstration may sleep or be paused due to resource limits.

| Resource | Link | Why share it? |
|---|---|---|
| Source and documentation | [GitHub repository](https://github.com/amardeeprana29/courier-logistics-tracking-system) | Demonstrates implementation, README, architecture, tests and reproducibility |
| Interactive API contract | [Swagger UI](https://courier-logistics-tracking-system-production.up.railway.app/swagger-ui/index.html) | Shows the REST API structure and supported operations |
| Public synthetic tracking | [Tracking demo CLTS-20261230-50747F83E77B](https://courier-logistics-tracking-system-production.up.railway.app/api/public/tracking/CLTS-20261230-50747F83E77B) | Lets anyone see a real API response without an account |
| Health | [Application health](https://courier-logistics-tracking-system-production.up.railway.app/actuator/health) | Checks availability and can wake a sleeping service |
| Machine-readable specification | [OpenAPI JSON](https://courier-logistics-tracking-system-production.up.railway.app/v3/api-docs) | Useful for developers and API integration |

At the time of writing, the updated documentation still needs to be reviewed and published with owner approval. Only claim it is visible on GitHub after confirming the approved commit was pushed. The previously verified public demo already exists, but availability should be checked before sharing.

**Do not send:**
- Administrator email/password, JWTs, Postman populated secret environments, signing keys, database credentials, private DB host or backups.
- Real customer contacts, addresses, actual tracking numbers, serialized private account responses or database screenshots containing hashes.
- Localhost URLs, because they work only on your computer.
- Railway project administration links or claims of guaranteed 24/7 uptime.

Example recruiter message:

> I have completed a Java/Spring Boot backend portfolio project for courier and logistics tracking, with 82 implemented REST APIs, JWT role-based authorization, transactional shipment operations, MySQL, automated testing and Docker deployment.
>
> GitHub: https://github.com/amardeeprana29/courier-logistics-tracking-system
>
> Swagger API documentation: https://courier-logistics-tracking-system-production.up.railway.app/swagger-ui/index.html
>
> Public synthetic tracking demo: https://courier-logistics-tracking-system-production.up.railway.app/api/public/tracking/CLTS-20261230-50747F83E77B
>
> The hosted demo may take a short time to wake. Authentication is required for protected operations; the public tracking link does not require credentials.

Use these links only after reviewing the public README and checking availability. If the hosted demo is unavailable, share GitHub and say you can demonstrate the reproducible local version during the interview.

## 3. Understand which environment you need

| Mode | App URL | Database | Choose when |
|---|---|---|---|
| Railway (public read-only demo) | https://courier-logistics-tracking-system-production.up.railway.app | courier_logistics_cloud_db | Recruiter opening Swagger/public tracking; no cloud admin demo |
| Docker local (recommended technical demo) | http://localhost:8081 | courier_logistics_docker_db | Protected APIs, JWT, shipment creation, MySQL checks |
| Native local (Eclipse or Maven) | http://localhost:8080 | courier_logistics_db | Source walkthrough, local debugging or native AI |
| Automated tests | Test Spring context | courier_logistics_test_db | Regression/unit/integration proof only |

On a memory-constrained laptop use one application/database mode at a time. Optional Ollama needs additional memory. Avoid running Docker, native server, tests and AI inference all together unless the laptop can handle the load.

The environment names, account passwords and JWT secrets are separate. Never point tests at a demo or cloud database. Use existing initialized volumes and synthetic records when possible; do not create fresh accounts/schema for every interview.

## 4. Preparation checklist — before the interview

Do this 10–15 minutes before screen sharing, not while the interviewer is waiting.

- [ ] Open the GitHub README, architecture guide, and source in Eclipse.
- [ ] Check the hosted health endpoint and known public synthetic tracking once.
- [ ] Open hosted Swagger UI.
- [ ] Start local Docker or native server as your backup and verify health.
- [ ] Open Postman with the sanitized collection and matching local environment.
- [ ] Privately login with an eligible demo account; prepare a synthetic shipment and record only its safe IDs/reference.
- [ ] Check that local Swagger is enabled if you plan to use it.
- [ ] Open MySQL Workbench or the private container client for targeted read-only verification.
- [ ] If showing AI, start Ollama and verify the model before the interview; otherwise leave AI off.
- [ ] Prepare genuine test summary evidence or source tests; never claim a fresh pass if not rerun.
- [ ] Hide password manager, .env, Postman environment values, JWT login response, private account screens, notifications and unrelated tabs.
- [ ] Keep optional payment simulation and administrator bootstrap disabled unless specifically required for a local controlled workflow.

### 4.1 Wake Railway without repeated polling

Open [health](https://courier-logistics-tracking-system-production.up.railway.app/actuator/health). Alternatively:

```powershell
$cloud = "https://courier-logistics-tracking-system-production.up.railway.app"
Invoke-RestMethod "$cloud/actuator/health" -TimeoutSec 90
```

If the first request returns a startup 502 or times out, wait about 45–60 seconds, then retry once. Startup approximately 41 seconds was observed previously; it can vary. If still unavailable, inspect hosting plan/resource state privately or use local fallback. Do not try constant keepalive pings, quota circumvention or a paid upgrade without approval.

```powershell
Invoke-RestMethod "$cloud/api/public/tracking/CLTS-20261230-50747F83E77B" -TimeoutSec 90
```

Expected if the recorded deployment and demo data are still present: UP for health; a successful public tracking envelope with DELIVERED and seven milestones. The public response should not include sender/receiver identities, addresses, contacts, payment or internal IDs.

Open Swagger:

```powershell
Start-Process "$cloud/swagger-ui/index.html"
```

## 5. Resume local operation after a month — exact startup commands

### 5.1 Docker mode: regular resume (recommended)

Open PowerShell, launch Docker Desktop, and wait for its engine to be ready.

```powershell
cd "D:\My Project\courier-logistics-tracking-system"
git status --short
docker version
docker compose version
Test-Path .env
git check-ignore .env
docker compose --env-file .env config --quiet
docker compose --env-file .env up -d mysql app
docker compose ps
```

Wait for the application to start. Then:

```powershell
Invoke-RestMethod "http://localhost:8081/actuator/health"
```

Expected: `status: UP`. If the container is still starting, inspect `docker compose logs --tail 80 app` privately. Docker uses private MySQL service networking and a separate persistent volume. Do not start native MySQL just to run Docker, or expose MySQL publicly.

If `.env` is missing, stop and recover the saved private configuration or follow the setup guide. Do not replace an existing volume's credentials by blindly copying placeholders from .env.example. If the database volume is absent on a rebuilt laptop, follow the one-time schema initialization and bootstrap procedures in [Deployment guide](DEPLOYMENT-GUIDE.md) and [Administrator guide](ADMIN_ACCOUNT_SETUP.md). Bootstrap should not run again on an existing database. Never run `docker compose down -v` unless explicitly deleting disposable data after reviewing the consequence.

If local Swagger is disabled, edit only the private .env to set `DOCKER_COURIER_SWAGGER_ENABLED=true`, keeping bootstrap, payment simulation and AI false by default. Recreate the app:

```powershell
docker compose --env-file .env up -d --no-build --no-deps --force-recreate app
Invoke-RestMethod "http://localhost:8081/actuator/health"
Start-Process "http://localhost:8081/swagger-ui/index.html"
```

If the image is missing, build using the repository's Dockerfile:

```powershell
docker compose --env-file .env up -d --build mysql app
```

Use the known existing configuration, not arbitrary versions or new service definitions.

### 5.2 Native mode (optional)

Start your native MySQL 8 service, confirm port 3306 and the development schema exists, and restore the private development credentials. Do not run native server against the automated test schema. In PowerShell:

```powershell
cd "D:\My Project\courier-logistics-tracking-system"
java -version
.\mvnw.cmd -version
Test-NetConnection localhost -Port 3306

$env:COURIER_DB_URL = "jdbc:mysql://localhost:3306/courier_logistics_db"
$env:COURIER_SHOW_SQL = "false"
$env:COURIER_ADMIN_BOOTSTRAP_ENABLED = "false"
$env:COURIER_PAYMENT_SIMULATION_ENABLED = "false"
$env:COURIER_SWAGGER_ENABLED = "true"
$env:COURIER_AI_ENABLED = "false"

# Check presence only; do not print secrets.
Test-Path Env:COURIER_DB_USERNAME
Test-Path Env:COURIER_DB_PASSWORD
Test-Path Env:COURIER_JWT_SECRET
```

These three required values must be restored privately before starting. If missing, consult the setup and administrator guides for correct account setup and secure key handling; do not reuse the test or cloud values. PowerShell session variables do not automatically affect an already running Eclipse process. If running from Eclipse, provide the equivalent private environment settings in the project's launch configuration.

To run natively from this PowerShell session:

```powershell
.\mvnw.cmd spring-boot:run
```

In another terminal:

```powershell
Invoke-RestMethod "http://localhost:8080/actuator/health"
Start-Process "http://localhost:8080/swagger-ui/index.html"
```

Swagger requires its flag to be enabled; health is always public. If a second app mode is consuming resources, stop it normally. Prefer Docker mode when showing the end-to-end workflow.

### 5.3 After laptop format or clean recovery

1. Install the prerequisites from [Setup guide](SETUP-GUIDE.md): Git, JDK 25, Maven Wrapper usage, MySQL if native/tests, Postman, WSL 2 and Docker Desktop for Compose, optional Ollama/model.
2. Restore/clone the GitHub repository and approved documentation:

   ```powershell
   cd "D:\My Project"
   git clone https://github.com/amardeeprana29/courier-logistics-tracking-system.git
   cd courier-logistics-tracking-system
   ```

   Only clone if the working copy is genuinely absent. Do not overwrite another directory. Confirm commit and branch.
3. Restore private environment and DB backups safely. If recreating an empty schema, follow the relevant exact schema/security initialization and admin bootstrap from the setup/deployment guides. Never import an unreviewed backup against the active database.
4. Restore/import the sanitized Postman files, use actual IDs, set private variables locally and verify health.
5. Run the isolated Maven test baseline only if confirming the restoration, not against your local or cloud demo database.
6. Use the five-minute demo below, or perform the deeper practical workflow in an intentionally safe local synthetic database.

## 6. Postman and Swagger — know the difference

### 6.1 Why Swagger is used

Swagger UI is an interactive view of the application's generated OpenAPI contract. It groups and explains HTTP routes, parameters, DTO request/response shapes, and Bearer authorization. An interviewer can quickly assess the API's surface without installing Postman. It is not a custom frontend, a security bypass, or a replacement for business logic/tests. When enabled, protected operations still require the proper JWT and role.

Postman is useful for preparing practical requests, selecting environments, saving safe sample variables, validating expected statuses and extracting response IDs/tokens through scripts. Swagger and Postman are complementary clients of the same HTTP backend.

Use the public Swagger page to show the module structure; use local Postman to demonstrate protected writes. Never authorize with a cloud administrator token on a shared screen.

### 6.2 Import the collection once

From the repository root:

```powershell
Get-ChildItem .\postman -File
```

Expected two clean JSON files:

- `Courier-Logistics.postman_collection.json`
- `Courier-Logistics.postman_environment.example.json`

Open Postman → choose a **private** workspace → Import → select the collection file → repeat for environment file → select **Courier Logistics — Local (SANITIZED TEMPLATE)** in the environment selector. Choose **Courier and Logistics Tracking System — 82 APIs** under Collections. The user reported import completion during Phase 8; a new computer may require this step again.

The collection has 11 folders and no extra infrastructure requests. The exported environment has empty secret/token values, 58 variables and local Docker URL by default. Do not overwrite the clean repository JSON files with an export from a populated environment. Do not run the entire collection all at once.

### 6.3 Configure Postman locally (before screen sharing)

| Environment variable | What to set |
|---|---|
| baseUrl | http://localhost:8081 for Docker or http://localhost:8080 for native |
| accountEmail, password | Private email/password of the selected local account |
| accessToken | Automatically captured by successful Login; used for authenticated and scoped business APIs |
| adminToken | Captured by ADMIN login; used by account management |
| staffToken | Captured by ADMIN/OPERATIONS_MANAGER login; used by staff-only operations |
| operationsManagerToken, customerToken, agentToken | Captured by respective logins, for private role switching |
| activeRole, activeAccountId, passwordChangeRequired | Automatically captured metadata |
| allowLocalWrites | false by default; set true only for an intentional synthetic local mutation |
| allowSensitiveActions | false; extra opt-in for cancellation, logical deletion, admin reset/deactivation |
| expectedStatus | Blank for normal success; temporarily set 401/403/404/409 for one deliberate negative test, then clear |
| customerId, agentId, warehouseId, shipmentId, packageId, paymentId, historyId | Actual IDs from synthetic create/lookup operations; no hard-coded ID assumption |
| trackingNo | Actual synthetic tracking number captured by booking |
| deliveryDate | Today or future ISO date, e.g. tomorrow |
| paymentMethod | CASH by default |
| nextShipmentStatus | Next legal status for selected shipment |
| accountRole, newAccountEmail, temporaryPassword | For admin provisioning if needed; private password, unique synthetic account email |

Find a future date with PowerShell:

```powershell
(Get-Date).AddDays(3).ToString("yyyy-MM-dd")
```

Use the result as deliveryDate. The generated Postman scripts use JSON-safe local variable interpolation for text/credentials. Editing raw request bodies requires valid JSON. Required numeric IDs must be provided as positive integers. Change synthetic email/contact/vehicle/code values if already used in the local demo.

The collection's guard allows local loopback requests, and permits only the known Railway **public tracking GET** remotely. Do not bypass that guard for the hosted demo. Health and Swagger are opened separately in browser/PowerShell, not counted in the collection.

### 6.4 Login and authenticated user

Before screen sharing, set private accountEmail/password and open folder **01 Authentication (4)** → **Login**.

- Method/path: POST /api/auth/login.
- Expected 200; data contains accessToken, tokenType Bearer, expiresIn (900 seconds at baseline), and user role/passwordChangeRequired.
- The post-response script saves the token into the private selected environment. Do not copy the full response into public documents.
- Select **Get authenticated user** (GET /api/auth/me), expect 200. Show only the synthetic role and allowed nonsecret metadata.
- Business requests are denied while passwordChangeRequired=true. If this is a newly provisioned account, set newPassword, enable local writes for the intended action, send **Change password** (PATCH /api/auth/change-password), and log in again with the new password. Set password to the new password privately. The collection clears all cached role tokens after successful password change/logout/reset/deactivation as a conservative client-side measure; re-login as needed.
- If a JWT expires, login again. Never add a refresh endpoint, widen access rights or disable security for the interview.

To demonstrate a protected operation in **local Swagger**, use Authorize with a valid local bearer token in the configured security scheme. If the UI asks for the token value, enter the raw JWT, not a double Bearer prefix. Do it privately before sharing. Clear authorization when finished.

## 7. Five-minute recruiter or high-level interview demo

This is the recommended short demonstration. It should work even without creating a new shipment live.

| Time | Show | What to explain |
|---|---|---|
| 0:00–0:45 | GitHub README and project summary | Purpose, Java/Spring Boot, 82 APIs, backend-only architecture |
| 0:45–1:30 | Swagger UI with module tags | API contracts, DTO validation, four roles and required bearer authorization |
| 1:30–2:20 | Hosted public tracking | Actual synthetic delivered shipment, seven milestones, intentionally redacted response |
| 2:20–3:20 | Local Postman protected shipment read and related payment/history | JWT role, aggregate and lifecycle; never show login secret/token |
| 3:20–4:20 | One diagram/source excerpt or safe MySQL check | Shipment business transaction, agent assignment, warehouse inventory and delivery state |
| 4:20–5:00 | Regression summary, Docker/Railway, optional AI overview | Recorded 213/213, deployment choices and honest limitations |

Use only enough detail to communicate the backend. If asked about AI, explain that it is an optional local assistant backed by Ollama, not an external chatbot making unrestricted database changes. Show the AI demo only when the model is already warm and the interviewer wants it.

If cloud is down, switch to local Swagger and a prepared local synthetic shipment; explain that the portfolio host can sleep or be quota-limited. Do not spend the interview debugging hosting.

### What to say while showing the known public demo

> This is a synthetic shipment that was successfully delivered in the verified deployment. Public tracking gives only the status, estimated delivery date, tracking milestones and timestamps. It does not expose customer identity, addresses, contact numbers, payment details, or internal entity IDs. Protected APIs return role-appropriate data only.

Previously verified cloud result: tracking number CLTS-20261230-50747F83E77B, route Bengaluru → Hyderabad, DELIVERED, seven milestones, CASH/SUCCESS, INR 225.00. Warehouse occupancy and weight returned to zero; agent became available. The public response does not show the private amount or agent data—those facts came from earlier authorized verification.

## 8. Detailed live technical demo (15–25 minutes, local only)

Use this if the technical interviewer asks to see how the business operations actually work. Rehearse before screen sharing in a disposable/approved synthetic local database. The documented time is a planning estimate, not a guarantee.

**Do not execute all 82 requests sequentially.** Some deliberately represent alternate or mutually exclusive states. For the main demonstration, create a single CASH shipment through the normal success path. Use a second record for optional cancellation/payment simulations so the main delivered example remains intact.

### 8.1 Prepare entities and accounts

Login as the existing local ADMIN account privately. Ensure the current account has completed mandatory password change. In the selected local environment, set allowLocalWrites=true only when ready for the following synthetic operations; leave allowSensitiveActions=false.

| Postman folder / request | Method and route | Expected and captured values |
|---|---|---|
| 03 Customers / Create customer | POST /api/customers | 201, capture customerId |
| 04 Delivery Agents / Create delivery agent | POST /api/delivery-agents | 201, capture agentId; initially unavailable |
| 04 Delivery Agents / Update availability | PATCH /api/delivery-agents/{id}/availability | 200, availabilityStatus=true |
| 05 Warehouses / Create warehouse | POST /api/warehouses | 201, capture warehouseId; active OPEN, zero inventory |
| 02 Account Management / Create account (optional) | POST /api/accounts | 201, active linked CUSTOMER or DELIVERY_AGENT, mandatory password change |

The collection already contains synthetic bodies. If you reuse an active customer, available agent and OPEN warehouse, set the real IDs and skip re-creating them. Unique email, contact, vehicle, license and warehouse code values must not collide. For a clean demo use synthetic unique suffixes and the correct field formats. Do not duplicate real people.

For role demonstration, set accountRole=CUSTOMER, newAccountEmail to a unique synthetic email and temporaryPassword privately; the collection associates customerId and null agent. For accountRole=DELIVERY_AGENT, it associates agentId and null customer. ADMIN and OPERATIONS_MANAGER have both profile IDs null. Complete first-login password change separately for each newly created account; preferably prepare accounts before the call. The collection clears stored tokens after password changes, so log in as the desired role again. It never exposes real tokens in the exported template.

### 8.2 Book the synthetic CASH shipment

In **06 Shipments (18)** choose **Create shipment**. Confirm:
- customerId refers to active customer.
- agentId refers to active available agent without ongoing shipment.
- warehouseId refers to active OPEN warehouse with enough remaining package/weight capacity.
- source Bengaluru, destination Hyderabad, paymentMethod CASH.
- deliveryDate is current/future ISO date.
- weight 2.50 kg, packageCount 1, fragile true in the sample body.

Expected POST /api/shipments → 201 (ORDER_PLACED). Save/capture shipmentId, trackingNo, packageId, paymentId, historyId when present in the response. The collection extracts these from the nested aggregate. If a child ID is not present, retrieve it using the corresponding shipment lookup below.

The sample charge is 50 base + 30 × 2.50 + 100 fragile = **INR 225.00**. This demonstrates formula-based pricing, not a payment gateway.

Use these reads:

| Request | Path | Expected |
|---|---|---|
| Get shipment by id | GET /api/shipments/{id} | 200, ORDER_PLACED, aggregate details under staff role |
| Get package by shipment id | GET /api/packages/shipment/{shipmentId} | 200, package details, capture packageId |
| Get payment by shipment id | GET /api/payments/shipment/{shipmentId} | 200, PENDING, amount 225 if unchanged sample |
| Get tracking history by shipment id | GET /api/tracking-history/shipment/{shipmentId} | 200, initial ORDER_PLACED event |
| Get delivery agent by id | GET /api/delivery-agents/{id} | 200, availabilityStatus=false |
| Get warehouse by id | GET /api/warehouses/{id} | 200, inventory remains at pre-shipment level |
| Track shipment | GET /api/public/tracking/{trackingNo} | 200, status and safe milestones only; no JWT |

Explain: booking is atomic. Existing profile/agent/warehouse are validated and locked where required, agent is reserved, the shipment and package/payment/history are associated and persisted. Warehouse capacity is checked during booking; actual inventory is counted at IN_WAREHOUSE. If any required part fails, the transaction should not leave a partially created aggregate.

### 8.3 Complete the legal shipment workflow

Use the same **Update shipment status** request (PATCH /api/shipments/{id}/status) with the same shipmentId. For each transition set nextShipmentStatus in the environment and use a meaningful synthetic trackingLocation/remarks. For a simple demonstration, the staff/admin performs all steps. If using the assigned DELIVERY_AGENT, only PICKED_UP, OUT_FOR_DELIVERY, DELIVERED, DELIVERY_FAILED are permitted by that role and legal state conditions.

| Step | nextShipmentStatus | Expected observable result |
|---:|---|---|
| Initial | ORDER_PLACED | Initial history, agent reserved, pending CASH payment |
| 1 | PICKUP_SCHEDULED | Scheduled pickup |
| 2 | PICKED_UP | Pickup state / timestamp |
| 3 | IN_WAREHOUSE | Occupancy +1 package, weight +2.50 kg for sample; warehouse_occupied=true |
| 4 | IN_TRANSIT | Occupancy −1 package/−2.50 kg; warehouse_occupied=false |
| 5 | OUT_FOR_DELIVERY | Out for delivery |
| 6 | DELIVERED | Delivered timestamp, CASH SUCCESS, agent released |

Each permitted PATCH returns HTTP 200. Seven total history events for the clean success path (initial state plus six transitions). Skip or repeat of a state is a conflict, not a valid action. Do not try to modify terminal DELIVERED shipments.

A representative first status PATCH body is:

```json
{
  "status": "PICKUP_SCHEDULED",
  "location": "Bengaluru",
  "remarks": "Synthetic pickup scheduled"
}
```

The collection's current body uses nextShipmentStatus and trackingLocation variables. Edit remarks per step if meaningful. Remarks are mandatory for DELIVERY_FAILED and RETURN_IN_TRANSIT; those are alternative paths and not required for the straight-through demo.

After delivery, fetch the shipment, payment, agent, warehouse, history and public tracking again. Expected: DELIVERED, payment SUCCESS and paidAt populated, agent available if no subsequent assignment, warehouse inventory restored to its initial values, tracking seven milestones. The public endpoint shows privacy-safe milestones without payment or contact values.

### 8.4 Show the security boundaries (two or three requests)

Use only a controlled local environment and pre-provisioned synthetic roles. Select the role via Login or copy its privately cached token into accessToken when permitted. The role stored by the server determines authorization, not the request body.

| Local verification | How to show | Expected |
|---|---|---|
| No token | Set accessToken empty and expectedStatus=401; send Get shipment by id | 401 |
| Wrong role | Login synthetic CUSTOMER, set staffToken to that private token temporarily, expectedStatus=403; send staff-only Get all shipments | 403 |
| Own shipment | With owning customer accessToken, valid actual shipmentId, clear expectedStatus, Get shipment by id | 200 |
| Different owner's shipment | Use a known unrelated synthetic shipmentId with current CUSTOMER accessToken and expectedStatus=404 | 404 (ownership concealment) |
| Assigned agent | With assigned agent accessToken, GET its eligible shipment; compare shape with staff response | 200, restricted view |
| Agent attempting payment read | Use agent accessToken, valid paymentId, expectedStatus=403; Get payment by id | 403 |
| Public tracking | No Auth, known synthetic trackingNo | 200, redacted data |

Restore the original synthetic IDs and correct token variables after each negative check; clear expectedStatus. If testing an absent token, the Postman guard allows a missing token when expectedStatus=401; never set expectedStatus just to hide a defect. Avoid login/token response leakage during screen sharing. For the staff-only wrong-role test, re-login as ADMIN/OPERATIONS_MANAGER afterwards to restore staffToken (do not leave the unauthorized role in the staff variable). A former agent should lose access following authorized reassignment; demonstrate only on a separate eligible synthetic record if relevant.

Optionally show a safe validation error such as a customer create body with an invalid contact format, expected 400. Do not do brute-force, rate-limit exhaustion, uncontrolled load tests or destructive operations on the hosted demonstration.

### 8.5 Optional alternate workflows

**Cancellation (local only):** book a separate synthetic shipment still in ORDER_PLACED/PICKUP_SCHEDULED. Temporarily enable allowSensitiveActions=true in the private local Postman environment. Send Cancel shipment (PATCH /api/shipments/{id}/cancel) with a synthetic cancellation reason and location. Expected CANCELLED, appropriate payment state, released agent and history. Reset sensitive action flag immediately. Do not cancel the completed shipment.

**Noncash simulation (local only):** only if specifically asked, enable the server's payment simulation feature, recreate/restart app, and create a separate eligible UPI/CARD/NET_BANKING shipment. PATCH /api/payments/{id}/process body {"successful": false} returns HTTP 200 with FAILED when eligible; retry with true returns SUCCESS. Noncash delivery requires successful payment. CASH is settled at delivery; do not process it through the simulation endpoint. Feature disabled returns 403 for processing. Restore server flag=false afterwards. There is no real payment gateway or charge.

For delivery failures/returns, capacity conflicts, reassignment, duplicate entries, logical deletion and rollback tests, explain the rules from the architecture and testing guides or perform selected safe alternative scenarios only if asked. No need to demonstrate all business branches in one interview.

## 9. Practical database verification — privacy-safe

This is the strongest backend demonstration after the HTTP workflow. It confirms persisted state and relationships. Use a local authorized database with synthetic records only. MySQL Workbench can connect to native dev on localhost:3306 with the appropriate private credentials. Local Docker MySQL does not publish 3306; do not open it publicly to show Workbench. Instead use the existing private container client:

```powershell
docker compose exec mysql sh -c 'exec mysql --protocol=TCP -h 127.0.0.1 -u "$MYSQL_USER" -p "$MYSQL_DATABASE"'
```

Enter the private password off screen. First verify the selected schema:

```sql
SELECT DATABASE(), CURRENT_USER();
SHOW TABLES;
```

For Docker expect courier_logistics_docker_db; native expects courier_logistics_db. Do not connect to the cloud for an interview database demonstration.

Replace only the placeholder with the actual local synthetic tracking number saved by POST /api/shipments.

```sql
SET @tracking_no = 'REPLACE_WITH_LOCAL_SYNTHETIC_TRACKING_NUMBER';

SELECT id, tracking_no, status, source, destination, weight,
       warehouse_occupied
FROM shipments WHERE tracking_no = @tracking_no;

SET @shipment_id = (
    SELECT id FROM shipments WHERE tracking_no = @tracking_no
);

SELECT package_type, package_count, fragile
FROM packages WHERE shipment_id = @shipment_id;

SELECT amount, payment_method, payment_status, paid_at
FROM payments WHERE shipment_id = @shipment_id;

SELECT previous_status, status, event_timestamp
FROM tracking_history WHERE shipment_id = @shipment_id
ORDER BY event_timestamp, id;

SELECT d.id, d.active, d.availability_status
FROM delivery_agents d
JOIN shipments s ON s.delivery_agent_id = d.id
WHERE s.id = @shipment_id;

SELECT w.id, w.current_occupancy, w.current_weight,
       w.capacity, w.capacity_weight, w.operational_status
FROM warehouses w
JOIN shipments s ON s.warehouse_id = w.id
WHERE s.id = @shipment_id;
```

For the sample delivered shipment expect one shipment, package, payment SUCCESS, seven events, released agent and warehouse occupancy restored (0 only if it started empty and no other shipment uses it). If results differ, inspect the actual state and preconditions; do not manually edit records to make an interview demonstration look correct.

Do not use SELECT * from user_accounts or display passwords/hashes, emails/contacts or real addresses. The testing guide contains 19 read-only cross-module integrity queries. The earlier invariant checks all returned zero violations; that is historical evidence, not an assertion that current data or a reconstructed query was freshly verified.

## 10. Optional Spring AI demo — only after core APIs

What the feature does: Spring AI integrates the ChatClient with local Ollama (qwen3:1.7b) and application-authorized shipment tools for status/history. It does not grant unrestricted database or shell access, change shipment data, process payments or bypass authorization.

**The Railway AI controller is disabled.** Do not try to demonstrate AI with the hosted domain. Use a local model and the local synthetic shipment you just created or prepared. Verify any generated answer against the actual shipment API.

### 10.1 Docker local AI mode

For the existing Docker mode:

1. In the private local .env, set DOCKER_COURIER_AI_ENABLED=true. Keep bootstrap and payment simulation off. Model remains qwen3:1.7b.
2. Start optional profile, download model if absent, and recreate app:

```powershell
docker compose --env-file .env --profile ai up -d mysql ollama
docker compose --profile ai exec ollama ollama list
docker compose --profile ai exec ollama ollama pull qwen3:1.7b
docker compose --env-file .env --profile ai up -d --no-build --no-deps --force-recreate app
Invoke-RestMethod "http://localhost:8081/actuator/health"
```

The pull may take time; do it before the interview and skip if the correct model is already available. The app uses http://ollama:11434 on the private Compose network. Do not set this container's provider URL to localhost.

3. Login locally with authorized role. Select **11 Spring AI Assistant (1)** → **Ask assistant**:

   ```text
   POST /api/ai/assistant
   ```

   JSON body:
   ```json
   {
     "message": "What is the status of my shipment REPLACE_WITH_LOCAL_SYNTHETIC_TRACKING_NUMBER?"
   }
   ```

   The collection uses the actual trackingNo environment variable. Expected 200 if the provider is available and the user is authorized; data contains answer and timestamp. Answer wording varies. Compare status/history with GET /api/shipments/tracking/{trackingNo} or the matching authorized endpoint. The documented guard defaults allow five requests per account per minute and one concurrent model inference per application instance. Rate rejection is 429; occupied inference slot/provider unavailable is 503. Do not repeatedly trigger the assistant if slow.

4. After demonstration set DOCKER_COURIER_AI_ENABLED=false in private .env, then:

```powershell
docker compose --env-file .env up -d --no-build --no-deps --force-recreate app
docker compose --profile ai stop ollama
```

### 10.2 Native local AI mode (alternative, not concurrent)

If native Ollama is already installed and running, verify it:

```powershell
ollama list
Invoke-RestMethod "http://localhost:11434/api/tags"
```

If qwen3:1.7b is absent:

```powershell
ollama pull qwen3:1.7b
```

If no provider is running, start Ollama through its Windows app or `ollama serve` in a separate terminal (only if port 11434 is not already in use). Set the native app variables before starting/restarting Spring Boot:

```powershell
$env:COURIER_AI_ENABLED = "true"
$env:COURIER_AI_BASE_URL = "http://localhost:11434"
$env:COURIER_AI_MODEL = "qwen3:1.7b"
.\mvnw.cmd spring-boot:run
```

Use baseUrl http://localhost:8080 and a real synthetic tracking number from the **native** database; a Docker tracking number may not exist there. After the demo stop Spring Boot, set COURIER_AI_ENABLED=false before next normal run, and stop Ollama if not needed.

Good explanation: "The LLM is an optional interface for authorized retrieval. The Spring Boot services and database remain the source of truth, so a model answer is never a replacement for a protected API or transaction."

## 11. Demonstrate automated testing without unnecessary reruns

The latest recorded regression passed 213 tests in 19 suites, with no failures/errors/skipped. There are 23 test Java files, including a support class and three prior standalone concurrency programs not counted in JUnit execution. The source inventory independently reconciles to 206 ordinary @Test cases plus seven parameterized cases.

Useful examples to open in Eclipse:

| File / suite | What it demonstrates |
|---|---|
| service/ShipmentServiceTest.java | 21 ordinary tests for booking, pricing, lifecycle, inventory, CASH settlement and cancellation |
| service/PaymentServiceTest.java | 31 executions including parameterized prohibited shipment/payment states |
| integration/BusinessAuthorizationIntegrationTest.java | Role, ownership, public redaction, profile/agent assignment and revocation |
| integration/CrossModuleConcurrencyTest.java | Six targeted actual MySQL race/locking cases |
| integration/TransactionRollbackTest.java | Six forced rollback cases across related data |
| security/JwtServiceTest.java | Signing/expiry, issuer/audience, version and invalid token cases |
| ai/AiRequestGuardTest.java | Limits and busy slot behavior without model/provider |

If the interviewer asks to run a small isolated test, select a unit test, for example:

```powershell
cd "D:\My Project\courier-logistics-tracking-system"
.\mvnw.cmd "-Dtest=ShipmentServiceTest" test
```

Expected baseline 21 tests, BUILD SUCCESS, if the exact code and environment work. This is a targeted proposed command, not a new test run performed for this guide.

For a full regression before a later release, use the dedicated MySQL test schema/user and test JWT key per [Testing guide](TESTING-GUIDE.md), then `.\mvnw.cmd clean test`. Never rerun tests against the manual or Railway demo database. Stop other heavyweight processes if memory is restricted. Keep genuine Maven output or Surefire report summary; do not fabricate report screenshots. Do not rerun full regression during a five-minute recruiter demo.

## 12. Technical walkthrough — source code to show

Use Eclipse and the existing layered package com.courier.logistics. Open only the relevant files rather than every entity/controller.

| Topic | Suggested source | What to explain |
|---|---|---|
| HTTP layer | ShipmentController.java | Routes, request binding, validation, service call, ResponseEntity |
| Business rules | ShipmentService.java | Lifecycle enum, conditional transitions, entity validation, transaction isolation and locking, aggregate changes |
| Persistence | ShipmentRepository.java and related repository lock methods | Spring Data JPA, PESSIMISTIC_WRITE and query-based conflict checks |
| DTO contract | ShipmentRequest.java, ShipmentResponse.java | Explicit API contract, validation, controlled response mapping |
| Security | SecurityConfig.java, JwtService.java, BusinessAccessPolicy / ShipmentAccessPolicy | Stateless Bearer JWT, deny-by-default route security, service ownership rules, redaction |
| Exception handling | GlobalExceptionHandler.java | Standard error mappings, validation, generic unauthorized/not-found and conflict handling |
| AI | LogisticsAiService.java, LogisticsAiTools.java, AiRequestGuard.java | ChatClient, tools use authorized scope and rate/concurrency protection |
| Tests | Selected suite from section 11 | Assert expected business behavior and persistent consistency |
| DevOps | Dockerfile, compose.yaml, .env.example | Build/runtime, private database network, persistent volume, placeholder-only config |

Explain a typical request path: client → JWT/security filter → controller/DTO validation → transactional service and access policies → repositories/JPA → MySQL → role-appropriate response. A cloneable backend, interactive OpenAPI and a clean Postman collection provide the demonstration interface without a separate web frontend.

## 13. Common interview follow-up questions

| Question | Short accurate answer |
|---|---|
| Why Spring Boot? | Faster configuration and dependency integration, REST controllers, validation, JPA, security, actuator and packaging in a single Java service. |
| Why MySQL? | The project models relational entities, unique identifiers, foreign-key relationships and transactional consistency across shipment operations. |
| Why DTOs? | Explicit input/output contracts, validation, avoid exposing uncontrolled entity relationships; agent/public response shapes are restricted. |
| Why @Transactional? | Booking and lifecycle operations change multiple related records. All related changes must commit or roll back together. |
| Why pessimistic locks and READ_COMMITTED? | Coordinate concurrent operations on relevant records and reduce races such as duplicate assignment or inventory overflow. The project tested selected concurrency scenarios; not an exhaustive load guarantee. |
| What happens on double booking? | Service checks availability/ongoing assignments while coordinating locks; conflicting operation is rejected. |
| Why JWT instead of server session? | Stateless API authentication, signed short-lived access tokens; token version checks allow revocation after logout/password/account changes. |
| What does Spring Security handle? | Authentication, endpoint/role access and method authorization; service access policies enforce ownership/assignment, and response DTOs control visibility. |
| Why return 404 for other customers' private shipments? | Conceals existence of an unauthorized private resource, instead of exposing whether it belongs to another account. |
| Why Swagger and Postman? | Swagger documents/interacts with the OpenAPI contract; Postman organizes concrete request bodies, environments and test assertions. Neither grants authorization by itself. |
| What happens when a shipment is delivered? | Valid transition checks payment eligibility, updates shipment/history, settles eligible CASH payment and releases agent/warehouse operational state as applicable. |
| Is it a real UPI/payment gateway? | No. Noncash outcomes are simulated locally and disabled in cloud; CASH lifecycle is recorded by business logic. |
| Why Docker? | Reproducible application/runtime packaging, private network, persistence in a named DB volume and explicit env configuration. |
| Why Railway? | A small publicly accessible Java backend demo with private MySQL; sleep and quotas are limitations, so I maintain local fallback. |
| Why AI? | Demonstrates optional AI tool calls for read-only shipment assistance within existing authorization policies; deterministic APIs remain authoritative. |
| Is it production-ready? | It is a tested portfolio system, not an independently audited production service. Migration strategy, backup drills, monitoring, scaled rate limits and further operational hardening would be needed. |
| Why no frontend? | The goal was a backend engineering portfolio; REST clients, Swagger and public tracking demonstrate functionality directly. |

For a deeper interview, use the architecture, API, security and testing guides rather than memorizing inaccurate claims.

## 14. Screenshots and optional demo video

Capture evidence only after the relevant check genuinely succeeds. Store private evidence in a controlled location; publish only reviewed, sanitized assets after owner approval. In Phase 9 prepare recruiter content and selected evidence; this document does not assert that new screenshots or video were produced.

Recommended minimal evidence:

1. Public Swagger module overview with no authorization token on screen.
2. Known public synthetic tracking response (DELIVERED with milestones) showing URL and no sensitive information.
3. Local protected staff shipment response or status change using synthetic data; mask token, login dialog and private fields.
4. Safe MySQL columns (shipment status, payment status, inventory/agent availability), without customer contacts or credential/hash fields.
5. Actual historical or newly run test summary with counts; keep exact commit/date.
6. Optional AI response with a synthetic tracking number and no personal prompts.

A concise video can be 2–3 minutes: 20 seconds project summary, 30 seconds Swagger/public tracking, 55 seconds local lifecycle/verification, 25 seconds security/testing/deployment limitations, optional AI only if already ready. Do not show private environment variables or screen-record login input; prepare authorization before recording.

## 15. Troubleshooting during interviews

| Symptom | Action |
|---|---|
| Hosted demo returns 502 or timeout | Wait once after health wake, retry, then use local fallback if unavailable. Do not repeatedly poll. |
| No Postman requests in sidebar | Reimport clean collection JSON, choose correct private workspace. |
| Postman shows unresolved baseUrl/IDs | Select sanitized environment; set correct baseUrl and actual IDs/valid future date. |
| Request skipped by safety guard | Check selected environment, eligible token, actual IDs and allowLocalWrites. Do not bypass remote guard; use local demo. |
| 401 | Token missing/expired/revoked, credentials invalid; login privately again. |
| 403 | Check actual role, mandatory password change and feature flags; do not weaken security. |
| 404 | Check tracking number, database environment and ownership/assignment. Other users' private resources are intentionally hidden. |
| 409 | Check current shipment state, agent availability, duplicates, capacity or payment; use new eligible synthetic fixture. |
| 400 | Check required body/parameters, format, enum, contact/date/ID; see API reference. |
| 429 | Stop repeated requests and wait; no brute force or rate-limit demonstration on cloud. |
| Local app health fails | Check Docker engine, Compose status/logs or native MySQL/JVM; verify schema and private credentials. |
| Warehouse inventory not zero after delivery | It may have other legitimate shipments. Compare pre/post and use the integrity guide, not manual SQL edits. |
| Local Swagger 401/404 | Check Swagger flag/recreation; use Postman if disabled. Authorization still applies. |
| AI busy, slow, missing or 503 | Confirm local flag, Ollama/model, proper internal/native URL, memory; compare actual deterministic API response and skip AI if not ready. |
| Interviewer asks for admin credentials | Explain protected operations can be demonstrated locally by you; share public tracking and Swagger, not privileged access. |

If a local demonstration fails under pressure, explain the real reason, switch to the architecture/source/test evidence, and recover later. Do not fabricate successful responses or use real customer data.

## 16. After the demonstration

- [ ] Clear expectedStatus and restore allowLocalWrites=false / allowSensitiveActions=false in private Postman environment.
- [ ] Clear private JWT/password variables and Swagger authorization if the environment/client will be shared; retain credentials only in an approved private store.
- [ ] Disable temporary local AI/payment simulation flags. Keep admin bootstrap disabled.
- [ ] Stop Docker normally if finished; preserve volumes.

```powershell
docker compose stop
```

If native running, terminate Spring Boot normally with Ctrl+C in its terminal. Stop local Ollama if no longer needed. Do not delete volumes or databases. Let Railway services sleep naturally. No paid plan or publication change is implied by this guide.

## 17. Final one-page reminder

1. **Before the call:** wake cloud health, verify public tracking, start local fallback.
2. **Quick show:** GitHub → Swagger → public tracking → local authorized read → source/testing.
3. **Technical show:** admin login (off screen) → customer/agent/warehouse → available agent → book CASH shipment → legal status sequence → public tracking → safe DB verification.
4. **Security:** 401 missing token, 403 wrong role, 404 other owner's resource, authorized own read 200.
5. **Optional:** local AI retrieval via qwen3:1.7b and verification against actual shipment API.
6. **Share:** repository, Swagger and synthetic public tracking; no credentials or private artifacts.
7. **Shutdown:** restore flags, clear secrets and stop local services without deleting data.

This runbook documents the practical sequence and recorded project evidence. Actual Postman import/client behavior was reported by the owner, not directly inspected; no new local or cloud execution, screenshot capture, deployment or source/Git modification was performed in preparing this guide. Validate current availability and your real synthetic fixture IDs before any demonstration.
