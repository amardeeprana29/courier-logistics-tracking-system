# Testing Guide — Courier and Logistics Tracking System

A practical runbook for rerunning tests, checking real HTTP behavior and validating MySQL business invariants. Use it after restoring the project, before an interview or after making a change.

**Verified project baseline (30 December 2026):**

| Metric | Reported result |
|---|---:|
| Application API operations (including optional AI) | 82 |
| Automated test suites | 19 |
| Executed automated tests | 213 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |
| Test Java source files | 23 |

The counts above are the previously recorded local regression results (also stated in the README). The test source at commit `3fbecda363552cd42a890fda3fe0edea539f54a9` independently reconciles to 206 ordinary `@Test` methods plus seven invocations from two parameterized payment tests. This document does not represent a fresh automated run. Cloud smoke checks and the synthetic delivered-shipment demonstration were verified separately, not a rerun of all 82 endpoints against the hosted deployment.

**Related documents:** [README](../README.md), [Setup guide](SETUP-GUIDE.md), [Administrator setup](ADMIN_ACCOUNT_SETUP.md), [API documentation](API-DOCUMENTATION.md), [Architecture](ARCHITECTURE.md), [Security](../SECURITY.md).

## 1. Test strategy

| Layer | Tool / purpose | When to use |
|---|---|---|
| Unit | JUnit + Mockito; isolated business/security logic, mocked repository/provider dependencies | Fast change-level feedback |
| Integration | Spring Boot test context, actual MySQL 8, transactions and real constraints | Full regression |
| Security | JWT, role/access policy, MockMvc/HTTP checks, rate limits, revocation and redaction | Changes to access/account flows |
| Concurrency | JUnit integration with synchronized concurrent workers and database locks | Changes to shipment, warehouse or payment transaction behavior |
| Rollback | Forced exception after database flush; verify persisted state remains consistent | Changes to cross-module transactions |
| Manual API | Postman or Swagger UI; real request and response | Targeted demonstration and smoke tests |
| Database | MySQL Workbench read-only SQL; aggregate, state and relationship cross-check | After a synthetic workflow |

The project is a backend-only monolith. It does not require a frontend, external payment gateway, cloud test database or running Ollama to execute its standard automated suite.

## 2. Safety and prerequisites

- Use Java 25, Maven Wrapper (`mvnw.cmd` on Windows), Git and MySQL 8.0.
- Test schema: **courier_logistics_test_db**.
- Test DB account: **courier_test@localhost**; privileges limited to the test schema.
- Native development schema: `courier_logistics_db`. Local Compose schema: `courier_logistics_docker_db`. Do not run the test suite against either of these or against Railway.
- Tests create and clean test records; use a disposable dedicated test database. Do not put business/demo data in it.
- Confirm MySQL is running on localhost:3306; test persistence configuration explicitly uses that address.
- Never place passwords or JWT keys in checked-in properties, SQL scripts, logs, screenshots, or exported Postman environments. Test keys must be distinct from dev, Docker and cloud keys.
- Do not create accounts, test destructive calls, attempt rate-limit exhaustion, or run load/concurrency tests on the public demo.
- Do not change Java implementation or disable authorization/constraints just to make a test pass.

### 2.1 Verify local tools

Open PowerShell:

```powershell
cd "D:\My Project\courier-logistics-tracking-system"
java -version
.\mvnw.cmd -version
Test-NetConnection localhost -Port 3306
```

Expected: Java/Maven use JDK 25 and TcpTestSucceeded is True if the local MySQL instance is listening.

### 2.2 Verify isolated test profile

Review the committed file:

```powershell
Get-Content src/test/resources/application-test.properties
```

Confirm these settings; the values below identify the existing configuration, not a replacement file:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/courier_logistics_test_db
spring.datasource.username=courier_test
spring.datasource.password=${COURIER_TEST_DB_PASSWORD}
spring.jpa.hibernate.ddl-auto=update
spring.jpa.open-in-view=false
spring.datasource.hikari.maximum-pool-size=10
spring.datasource.hikari.connection-timeout=10000
spring.datasource.hikari.connection-init-sql=SET SESSION innodb_lock_wait_timeout=10
courier.security.bootstrap.enabled=false
courier.security.jwt.secret=${COURIER_TEST_JWT_SECRET}
courier.security.jwt.issuer=courier-logistics-test
courier.security.jwt.audience=courier-logistics-test-api
courier.security.jwt.access-token-expiration-seconds=900
courier.security.login.rate-limit.per-ip=100
courier.security.login.rate-limit.global=1000
spring.ai.model.chat=none
spring.ai.model.embedding=none
courier.ai.enabled=false
```

The integration classes select the test profile; several also explicitly set test datasource properties. Dedicated login limiter tests override thresholds. BusinessAuthorizationIntegrationTest explicitly enables simulation for its test context. AI service/guard/tool unit tests do not need a real LLM.

### 2.3 Set test credentials in the current PowerShell session

Use the existing password for the limited test database account. This example avoids typing it directly into a PowerShell command history.

```powershell
$securePassword = Read-Host "Existing courier_test MySQL password" -AsSecureString
$env:COURIER_TEST_DB_PASSWORD = [System.Net.NetworkCredential]::new("", $securePassword).Password

# Generate a separate random 32-byte test signing key for this session.
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
$env:COURIER_TEST_JWT_SECRET = [Convert]::ToBase64String($bytes)

# Confirm presence without revealing either value.
Test-Path Env:COURIER_TEST_DB_PASSWORD
Test-Path Env:COURIER_TEST_JWT_SECRET
```

Both checks should be True. You can instead provide an existing private test key if your local workflow requires it. The environment variables remain accessible to child processes, so do not print them or share raw diagnostic output.

### 2.4 Verify database identity and security constraints

Connect in MySQL Workbench as the test account, or use this if the mysql client is on PATH:

```powershell
mysql -h localhost -P 3306 -u courier_test -p courier_logistics_test_db
```

Run:

```sql
SELECT DATABASE() AS schema_name, CURRENT_USER() AS db_account;
SHOW GRANTS FOR CURRENT_USER;
```

Expected database: `courier_logistics_test_db`. Account: `courier_test@localhost` (the configured MySQL account). Grants should not include business schemas.

If restoring on a fresh machine, first follow [Setup guide](SETUP-GUIDE.md) to create the dedicated schema/account using an authorized administrator. The test context uses Hibernate schema update; first run the targeted test below to initialize the schema and check the connection:

```powershell
.\mvnw.cmd "-Dtest=CourierLogisticsTrackingSystemApplicationTests" test
```

Expected: 2 tests, passing, including the console line `Connected Database: courier_logistics_test_db`. This is an actual database check, not just a successful TCP connection.

Before the full test suite, confirm the two account-management database prerequisites:

```sql
USE courier_logistics_test_db;
SELECT DATABASE();
SELECT lock_name FROM security_locks WHERE lock_name = 'ACCOUNT_MANAGEMENT';
SELECT CONSTRAINT_NAME, CONSTRAINT_TYPE, ENFORCED
FROM information_schema.TABLE_CONSTRAINTS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'user_accounts'
  AND CONSTRAINT_NAME = 'chk_user_account_role_association';
```

Expect exactly one ACCOUNT_MANAGEMENT row and an enforced CHECK constraint. If either is absent on a freshly initialized test schema, use the setup guide's post-schema SQL workflow and verify the target database explicitly. The repository's `docker/mysql/post-schema-init.sql` starts with `USE courier_logistics_docker_db`; **do not run it unchanged against a test schema**. Apply the lock-row and role-association constraint only to your intended isolated database, and only add the constraint if it does not already exist. If older inconsistent test rows prevent the constraint, inspect or restore the disposable schema; never remove the constraint to make the regression suite pass.

## 3. Run and validate the automated regression

From the repository root in the same PowerShell session:

```powershell
.\mvnw.cmd clean test
$testExitCode = $LASTEXITCODE
Write-Host "Maven exit code: $testExitCode"
```

Expected for the verified commit and correctly configured environment:

```text
Tests run: 213, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
Maven exit code: 0
```

Build time and log wording may vary. If any test fails, do not mark the run complete. Find the failing suite, fix the configuration/defect, rerun it, then run one full clean regression before release. The full clean run prevents stale report files from making the next counts misleading.

### 3.1 Check Maven Surefire reports

```powershell
$reports = Get-ChildItem target\surefire-reports -Filter "TEST-*.xml"
$summary = foreach ($file in $reports) {
    [xml]$report = Get-Content $file.FullName -Raw
    [pscustomobject]@{
        Suite = $report.testsuite.name
        Tests = [int]$report.testsuite.tests
        Failures = [int]$report.testsuite.failures
        Errors = [int]$report.testsuite.errors
        Skipped = [int]$report.testsuite.skipped
    }
}
$summary | Format-Table -AutoSize
$summary | Measure-Object -Property Tests,Failures,Errors,Skipped -Sum |
    Select-Object Property,Sum
Write-Host "Reported suites: $($reports.Count)"
```

Expected: 19 XML reports and totals 213 / 0 / 0 / 0 at the baseline. If a future approved source change adds tests, compare against the new documented baseline instead.

Read individual text reports in `target/surefire-reports/`. This directory is generated output, not source to commit. Capture the counts and commit hash for interview evidence if desired, without exposing secrets.

### 3.2 Targeted rerun commands

Run only the relevant class when diagnosing a problem. These examples are independent commands:

```powershell
.\mvnw.cmd "-Dtest=ShipmentServiceTest" test
.\mvnw.cmd "-Dtest=PaymentServiceTest" test
.\mvnw.cmd "-Dtest=BusinessAuthorizationIntegrationTest" test
.\mvnw.cmd "-Dtest=CrossModuleConcurrencyTest" test
.\mvnw.cmd "-Dtest=TransactionRollbackTest" test
.\mvnw.cmd "-Dtest=JwtServiceTest,PasswordPolicyTest,AuthenticationSecurityIntegrationTest" test
.\mvnw.cmd "-Dtest=AiRequestGuardTest,LogisticsAiToolsTest,LogisticsAiServiceTest" test
```

Run a specific source method:

```powershell
.\mvnw.cmd "-Dtest=CrossModuleConcurrencyTest#concurrentShipmentCreation_shouldPreventDoubleAssignment" test
```

When you need the full baseline evidence, run clean test again rather than summing old and partial reports.

## 4. Automated suite inventory

Source-verified counts by class:

| Test suite | Executed cases | Layer | Coverage |
|---|---:|---|---|
| `CourierLogisticsTrackingSystemApplicationTests` | 2 | MySQL integration | Spring context startup and verification of the actual MySQL test database. |
| `AiRequestGuardTest` | 8 | Unit / mocked | Per-account request limit, global inference slot, release, invalid limits. |
| `LogisticsAiToolsTest` | 7 | Unit / mocked | Rejects invalid tracking inputs and absent authenticated principal. |
| `AccountSecurityIntegrationTest` | 9 | MySQL integration | Concurrent bootstrap, mandatory password change, provisioning, role/profile CHECK, credential revocation, administrator protection, lifecycle and pagination. |
| `AuthenticationSecurityIntegrationTest` | 18 | MySQL integration | Login, token authentication/expiry/revocation, role authorization, health/public tracking, deny-by-default and password-change restriction. |
| `BusinessAuthorizationIntegrationTest` | 13 | MySQL integration | Profile/shipment ownership, redacted agent/public views, assignment changes, payment/history/package authorization, public rate limit and profile-deactivation revocation. |
| `CrossModuleConcurrencyTest` | 6 | MySQL integration | Double assignment, warehouse capacity, duplicate payment, cancellation/payment race, duplicate transition and pessimistic lock behavior. |
| `LoginRateLimitIntegrationTest` | 3 | MySQL integration | IP/global login rate limits, concurrent requests, independent IP limits. |
| `TransactionRollbackTest` | 6 | MySQL integration | Aggregate creation, warehouse entry/dispatch, online payment, cash delivery and cancellation/refund rollback. |
| `AccountAuthenticationServiceTest` | 20 | Unit / mocked | Credential verification, account/profile status, role mapping, email normalization, password encoding limits and principal/token version preservation. |
| `AccountPrincipalTest` | 6 | Unit / mocked | Authority mapping, active flags, credential erasure, password-change and principal metadata. |
| `CustomUserDetailsServiceTest` | 15 | Unit / mocked | Account lookup and normalization, role/profile relationship and security flags. |
| `JwtServiceTest` | 13 | Unit / mocked | JWT signature, expiry, issuer/audience, version, malformed/revoked tokens, inactive account and invalid role association. |
| `PasswordPolicyTest` | 20 | Unit / mocked | Minimum length, UTF-8 byte/Unicode constraints, confirmation, encoding, comparison and reuse. |
| `AccountManagementServiceTest` | 6 | Unit / mocked | Administrative authorization, stale token rejection, role association, self-protection and sort whitelist. |
| `AdminBootstrapServiceTest` | 4 | Unit / mocked | Initial administrator creation, existing-admin skip, occupied database and invalid email. |
| `LogisticsAiServiceTest` | 5 | Unit / mocked | Successful mocked provider result, invalid result, rate limit, busy and provider failure handling. |
| `PaymentServiceTest` | 31 | Unit / mocked | Reads, pagination, eligible noncash processing/retry, invalid input/association, prohibited shipment/payment states and transaction metadata. |
| `ShipmentServiceTest` | 21 | Unit / mocked | Booking constraints, price, transition validation, warehouse accounting, cash delivery, cancellation/refund and agent reassignment. |
| **Total** | **213** | **19 suites** | |

**Why 23 test source files but 19 suites?** IntegrationTestSupport is an abstract setup/cleanup helper. PaymentConcurrencyTest, ShipmentConcurrencyTest and WarehouseConcurrencyTest are older standalone Java main programs with no JUnit @Test methods. They use hard-coded local HTTP endpoints and pre-existing fixture assumptions. They are not part of the 213 executed cases and should not be run unchanged after security integration. Prefer the current CrossModuleConcurrencyTest integration suite.

The 31 PaymentServiceTest executions comprise 24 ordinary tests plus four prohibited shipment-status and three closed payment-status invocations. This is why counting only @Test annotations understates the result.

## 5. Manual API verification (Postman / Swagger)

Use a local development or Docker database with synthetic demo data. Do not use the automated test database for a manual workflow.

### 5.1 Start and verify

For Compose, from the repository root (after preparing the private .env; see setup guide):

```powershell
docker compose up -d
docker compose ps
Invoke-RestMethod "http://localhost:8081/actuator/health"
```

Expected: app and MySQL healthy/started, health response contains status UP. For native Spring Boot the equivalent health URL uses port 8080. Initialize database constraints and bootstrap an administrator using the project guides if needed. Enable Swagger locally only when needed, through the project's existing configuration.

Create a private Postman environment:

| Variable | Example value / source |
|---|---|
| baseUrl | http://localhost:8081 (Docker), http://localhost:8080 (native) |
| accessToken | data.accessToken from login; private |
| adminToken / customerToken / agentToken | Private role-specific tokens, never checked in |
| customerId, agentId, warehouseId | IDs from create responses |
| shipmentId, trackingNo, packageId, paymentId | IDs from the synthetic booking response |
| deliveryDate | A valid ISO date today or in the future |
| accountEmail / password / temporaryPassword / newPassword | Private values; do not export |

Use JSON bodies from [API documentation](API-DOCUMENTATION.md). Do not hard-code IDs 1/2/etc. if the corresponding records do not exist. Admin bootstrap is a one-time controlled operation and must be disabled immediately after successful provisioning.

Login: POST {{baseUrl}}/api/auth/login. In Postman, set Authorization type Bearer Token to the variable for the current role. Check mandatory password change before business requests. Use Swagger's Authorize control for the same token when Swagger is enabled.

Example Postman test script for login (Tests / Post-response):

```javascript
pm.test("Login succeeded", function () {
    pm.response.to.have.status(200);
    const body = pm.response.json();
    pm.expect(body.data.accessToken).to.be.a("string").and.not.empty;
});
if (pm.response.code === 200) {
    pm.environment.set("accessToken", pm.response.json().data.accessToken);
}
```

Use only a local/private environment. If sharing a collection, remove all saved tokens, passwords, private URLs and real response examples. Use placeholders rather than exported live environments.

### 5.2 Positive workflow — CASH shipment

| Step | Role | Request | Expected result |
|---:|---|---|---|
| 1 | Public | GET /actuator/health | 200, UP |
| 2 | Admin | POST /api/auth/login | 200, token; password-change flag checked |
| 3 | Admin | PATCH /api/auth/change-password (if required), then log in again | 200; former token revoked |
| 4 | Staff | POST /api/customers | 201, save customerId |
| 5 | Staff | POST /api/delivery-agents | 201, agent initially unavailable |
| 6 | Staff | PATCH /api/delivery-agents/{agentId}/availability | 200, availability true |
| 7 | Staff | POST /api/warehouses | 201, OPEN, zero occupancy |
| 8 | Admin | POST /api/accounts (CUSTOMER and DELIVERY_AGENT) | 201 per eligible linked account; password change required |
| 9 | Customer / agent | Login, complete first password change, re-login | Role-specific access confirmed |
| 10 | Staff | POST /api/shipments with paymentMethod CASH | 201, ORDER_PLACED; package, payment, initial history; agent unavailable |
| 11 | Staff | GET /api/shipments/{shipmentId}; GET package/payment/history via shipment ID | 200; verify associations |
| 12 | Staff | PATCH /api/shipments/{shipmentId}/status: PICKUP_SCHEDULED | 200 |
| 13 | Assigned agent or staff | PATCH status: PICKED_UP | 200 |
| 14 | Staff | PATCH status: IN_WAREHOUSE | 200; package count/weight added to warehouse |
| 15 | Staff | PATCH status: IN_TRANSIT | 200; warehouse occupancy released |
| 16 | Assigned agent or staff | PATCH status: OUT_FOR_DELIVERY | 200 |
| 17 | Assigned agent or staff | PATCH status: DELIVERED | 200; CASH payment SUCCESS, agent available |
| 18 | Public | GET /api/public/tracking/{trackingNo} | 200; status DELIVERED, seven milestones for this straight-through flow |
| 19 | Customer / staff | GET /api/payments/shipment/{shipmentId} | 200; SUCCESS |
| 20 | Staff | Verify DB state with section 6 | Consistent shipment, payment, agent, warehouse and history |

For each PATCH status request supply a valid status, location and suitable remarks, for example:

```json
{
  "status": "PICKUP_SCHEDULED",
  "location": "Bengaluru",
  "remarks": "Synthetic pickup scheduled"
}
```

Use the next legal state each time. New shipment pricing for weight 2.50 kg and fragile=true is INR 225.00 (50 + 30 × 2.50 + 100). Create synthetic packageCount=1 to keep warehouse cross-checks simple. Exact pricing is based on the booked data.

### 5.3 Targeted negative checks

Use separate synthetic fixtures for conflicts or cancelled/returned flows. Do not alter the delivered demo midway.

| Check | Expected result |
|---|---|
| Protected API without JWT, expired/revoked token or invalid login | 401 |
| CUSTOMER attempts account administration | 403 |
| Account needing password change attempts business operation | 403 |
| CUSTOMER reads another customer's shipment | 404 (ownership concealment) |
| DELIVERY_AGENT requests payment data | 403 |
| Former agent accesses reassigned shipment by ID | 404 |
| Customer self-update contains staff-only email | 403 |
| Invalid contact, invalid enum, malformed JSON or missing required field | 400 |
| Duplicate customer email/contact | 409 |
| Shipment created with agent unavailable or already assigned | 409 |
| Warehouse lacks enough package/weight capacity | 409 |
| Skip lifecycle state or repeat state | 409 |
| Cancel shipment after pickup | 409 |
| Set busy agent available or deactivate active customer | 409 |
| Complete noncash delivery with unpaid payment | 409 |
| Simulated process with flag disabled on local server | 403 |
| Public tracking unknown/invalid tracking number | 404 |
| Logout, then reuse prior access token | 401 |

Some malformed or disallowed requests may be rejected by security before MVC validation; exercise the intended role and a valid bearer token when checking boundary values. See API documentation for complete paths and access rules. Verify that failed business operations did not leave partial state.

### 5.4 Optional noncash simulation, cancellation and AI

Only local synthetic demo. To illustrate noncash processing, enable the existing payment simulation flag privately and restart/recreate the relevant app. Create a separate eligible shipment with UPI, CARD or NET_BANKING. PATCH /api/payments/{paymentId}/process with {"successful": false} → HTTP 200, FAILED; retry with {"successful": true} → 200, SUCCESS, then follow delivery transitions. The process uses simulated outcomes, not a real gateway. With simulation disabled, the endpoint should reject processing. Restore the flag to false after testing.

To demonstrate cancellation, book a different eligible shipment and cancel before pickup by PATCH /api/shipments/{id}/cancel with cancellationReason and location. Expect CANCELLED shipment, appropriate CANCELLED/REFUNDED payment state as applicable, released agent and history. Never issue DELETE against the hosted demo.

For Spring AI, follow the setup guide to start local Ollama and enable the feature. With an authorized token, POST /api/ai/assistant with {"message":"What is the status of my shipment {{trackingNo}}?"}. Verify the answer against protected shipment read API. The AI tool is read-only; if unavailable, check Ollama and model configuration; standard tests run without the live AI provider. AI is disabled on Railway.

## 6. MySQL verification

Use MySQL Workbench or the existing local mysql client. Choose the **manual demo schema** matching the running app. Do not run SQL against Railway or use an administrator session for unrelated data. All checks below are read-only except changing connection-local variables/schema selection.

```sql
SELECT DATABASE(), CURRENT_USER();
SHOW TABLES;
```

For native local demo: USE courier_logistics_db;
For local Docker demo: USE courier_logistics_docker_db; (execute inside the Docker MySQL instance, not native localhost unless separately exposed).
For inspecting disposable test records: USE courier_logistics_test_db; (JUnit fixtures are normally cleaned up automatically).

### 6.1 Trace one shipment

Replace the placeholder with the actual synthetic tracking number. All queries are deliberately limited to relevant operational fields; no passwords, private contact details or JWTs.

```sql
SET @tracking_no = 'REPLACE_WITH_SYNTHETIC_TRACKING_NUMBER';

SELECT id, tracking_no, status, source, destination, weight,
       customer_id, delivery_agent_id, warehouse_id, warehouse_occupied
FROM shipments WHERE tracking_no = @tracking_no;

SET @shipment_id = (SELECT id FROM shipments
                    WHERE tracking_no = @tracking_no);
SELECT id, shipment_id, package_type, package_count, fragile
FROM packages WHERE shipment_id = @shipment_id;

SELECT id, shipment_id, amount, payment_method, payment_status, paid_at
FROM payments WHERE shipment_id = @shipment_id;

SELECT previous_status, status, event_timestamp
FROM tracking_history WHERE shipment_id = @shipment_id
ORDER BY event_timestamp, id;

SELECT d.id, d.active, d.availability_status
FROM delivery_agents d
JOIN shipments s ON s.delivery_agent_id = d.id
WHERE s.id = @shipment_id;

SELECT w.id, w.operational_status, w.capacity, w.capacity_weight,
       w.current_occupancy, w.current_weight
FROM warehouses w JOIN shipments s ON s.warehouse_id = w.id
WHERE s.id = @shipment_id;
```

Expected for a straight-through delivered CASH shipment:
- One shipment in DELIVERED status, warehouse_occupied=false.
- Exactly one package and one payment with SUCCESS; paid_at populated.
- Seven lifecycle history events from ORDER_PLACED through DELIVERED.
- Assigned agent available again, assuming no subsequent assignment/deactivation.
- Warehouse inventory back to its pre-shipment values; zero on an otherwise empty synthetic warehouse.

### 6.2 Cross-module integrity audit

The following read-only checks reproduce the earlier 19 invariant categories using the documented schema. They can be rerun in a controlled local database after a workflow. Expected count for each is zero. The terminal states used for ongoing-shipment checks are DELIVERED/CANCELLED/RETURNED. Do not delete rows just because a count is nonzero: investigate the implicated records, confirm the test scenario and fix the underlying defect.

```sql
SELECT '01. Missing shipment payment' AS check_name, COUNT(*) AS violations
FROM shipments s LEFT JOIN payments p ON p.shipment_id = s.id
WHERE p.id IS NULL
UNION ALL
SELECT '02. Missing shipment package', COUNT(*)
FROM shipments s LEFT JOIN packages p ON p.shipment_id = s.id
WHERE p.id IS NULL
UNION ALL
SELECT '03. Missing tracking history', COUNT(*)
FROM shipments s
WHERE NOT EXISTS (SELECT 1 FROM tracking_history h WHERE h.shipment_id = s.id)
UNION ALL
SELECT '04. Orphan payments', COUNT(*)
FROM payments p LEFT JOIN shipments s ON s.id = p.shipment_id WHERE s.id IS NULL
UNION ALL
SELECT '05. Orphan packages', COUNT(*)
FROM packages p LEFT JOIN shipments s ON s.id = p.shipment_id WHERE s.id IS NULL
UNION ALL
SELECT '06. Orphan tracking events', COUNT(*)
FROM tracking_history h LEFT JOIN shipments s ON s.id = h.shipment_id WHERE s.id IS NULL
UNION ALL
SELECT '07. Duplicate shipment payments', COUNT(*)
FROM (SELECT shipment_id FROM payments GROUP BY shipment_id HAVING COUNT(*) > 1) x
UNION ALL
SELECT '08. Duplicate shipment packages', COUNT(*)
FROM (SELECT shipment_id FROM packages GROUP BY shipment_id HAVING COUNT(*) > 1) x
UNION ALL
SELECT '09. Duplicate tracking numbers', COUNT(*)
FROM (SELECT tracking_no FROM shipments GROUP BY tracking_no HAVING COUNT(*) > 1) x
UNION ALL
SELECT '10. Duplicate transaction references', COUNT(*)
FROM (SELECT transaction_reference FROM payments
      WHERE transaction_reference IS NOT NULL
      GROUP BY transaction_reference HAVING COUNT(*) > 1) x
UNION ALL
SELECT '11. Multiple ongoing shipments per agent', COUNT(*)
FROM (SELECT delivery_agent_id FROM shipments
      WHERE status NOT IN ('DELIVERED','CANCELLED','RETURNED')
        AND delivery_agent_id IS NOT NULL
      GROUP BY delivery_agent_id HAVING COUNT(*) > 1) x
UNION ALL
SELECT '12. Available agents with ongoing shipments', COUNT(*)
FROM delivery_agents d WHERE d.availability_status = TRUE
  AND EXISTS (SELECT 1 FROM shipments s WHERE s.delivery_agent_id = d.id
              AND s.status NOT IN ('DELIVERED','CANCELLED','RETURNED'))
UNION ALL
SELECT '13. Inactive available agents', COUNT(*)
FROM delivery_agents WHERE active = FALSE AND availability_status = TRUE
UNION ALL
SELECT '14. Ongoing shipments of inactive customers', COUNT(*)
FROM shipments s JOIN customers c ON s.customer_id = c.id
WHERE c.active = FALSE AND s.status NOT IN ('DELIVERED','CANCELLED','RETURNED')
UNION ALL
SELECT '15. Ongoing shipments of inactive agents', COUNT(*)
FROM shipments s JOIN delivery_agents d ON s.delivery_agent_id = d.id
WHERE d.active = FALSE AND s.status NOT IN ('DELIVERED','CANCELLED','RETURNED')
UNION ALL
SELECT '16. Invalid warehouse inventory', COUNT(*)
FROM warehouses WHERE current_occupancy < 0 OR current_weight < 0
   OR current_occupancy > capacity OR current_weight > capacity_weight
UNION ALL
SELECT '17. Incorrect shipment occupancy flag', COUNT(*)
FROM shipments WHERE (status = 'IN_WAREHOUSE' AND warehouse_occupied = FALSE)
   OR (status <> 'IN_WAREHOUSE' AND warehouse_occupied = TRUE)
UNION ALL
SELECT '18. Warehouse inventory mismatch', COUNT(*)
FROM warehouses w
LEFT JOIN (
    SELECT s.warehouse_id, SUM(p.package_count) AS packages,
           SUM(s.weight) AS weight
    FROM shipments s JOIN packages p ON p.shipment_id = s.id
    WHERE s.warehouse_occupied = TRUE GROUP BY s.warehouse_id
) inv ON w.id = inv.warehouse_id
WHERE w.current_occupancy <> COALESCE(inv.packages, 0)
   OR w.current_weight <> COALESCE(inv.weight, 0)
UNION ALL
SELECT '19. Delivered shipments without successful payment', COUNT(*)
FROM shipments s LEFT JOIN payments p ON p.shipment_id = s.id
WHERE s.status = 'DELIVERED'
  AND (p.id IS NULL OR p.payment_status <> 'SUCCESS');
```

The inventory check assumes one package record per shipment, independently verified by checks 02 and 08. Grouped duplicate checks return the number of offending key groups (not number of extra rows). Queries are reconstructed from the source-confirmed schema and previous integrity categories; the earlier all-zero verification applies to the historical run, not to a fresh execution of this reconstructed query.

### 6.3 Account integrity

```sql
SELECT COUNT(*) AS invalid_role_associations
FROM user_accounts
WHERE NOT (
    (role IN ('ADMIN','OPERATIONS_MANAGER')
        AND customer_id IS NULL AND delivery_agent_id IS NULL)
    OR (role = 'CUSTOMER'
        AND customer_id IS NOT NULL AND delivery_agent_id IS NULL)
    OR (role = 'DELIVERY_AGENT'
        AND customer_id IS NULL AND delivery_agent_id IS NOT NULL)
);

SELECT lock_name FROM security_locks
WHERE lock_name = 'ACCOUNT_MANAGEMENT';

SELECT CONSTRAINT_NAME, ENFORCED
FROM information_schema.TABLE_CONSTRAINTS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'user_accounts'
  AND CONSTRAINT_NAME = 'chk_user_account_role_association';
```

Expect 0 invalid associations, one lock row and enforced YES.

## 7. Concurrency and rollback evidence

CrossModuleConcurrencyTest has six cases:
- Two shipment bookings contend for the same agent; only one legitimate assignment.
- Concurrent warehouse arrival cannot exceed remaining capacity.
- Concurrent payment cannot process the same payment twice.
- Payment and cancellation race leaves consistent state.
- Simultaneous status updates cannot duplicate the transition.
- Pessimistic write lock blocks a competing transaction as expected.

TransactionRollbackTest has six cases:
- Full shipment aggregate creation rolls back.
- Warehouse arrival inventory increase rolls back.
- Warehouse dispatch inventory release rolls back.
- Online successful payment rolls back.
- Cash delivery payment and agent release roll back.
- Cancellation/refund rolls back.

These tests use actual MySQL, intentionally synchronize or fail transactions, inspect persistent state, and clean their fixtures. They demonstrate targeted race and atomicity behavior, not an exhaustive proof of production concurrency or load capacity.

## 8. Hosted demonstration — safe smoke checks only

The last verified Railway example was a synthetic Bengaluru → Hyderabad shipment, tracking number CLTS-20261230-50747F83E77B, DELIVERED, seven milestones, CASH/SUCCESS, INR 225.00, zero final warehouse occupancy and available agent. Do not distribute admin credentials or perform writes on the hosted demo.

```powershell
$baseUrl = "https://courier-logistics-tracking-system-production.up.railway.app"
Invoke-RestMethod "$baseUrl/actuator/health"
Invoke-RestMethod "$baseUrl/api/public/tracking/CLTS-20261230-50747F83E77B"
```

Expected if the same hosted deployment and synthetic record are still active: health UP and privacy-safe tracking data with status DELIVERED. Open Swagger UI at /swagger-ui/index.html and OpenAPI JSON at /v3/api-docs if enabled. Public links may have cold-start delay or be unavailable due to hosting limits. These are suggested checks; today’s availability was not retested while generating this guide.

## 9. Troubleshooting

| Symptom | Check / action |
|---|---|
| Maven Wrapper or Java unavailable | Verify Java 25, JAVA_HOME, PATH, project root; do not change dependency versions without cause. |
| Access denied for courier_test | Confirm the password and limited MySQL grants; don't substitute a privileged dev user. |
| Communications link failure | Start local MySQL, verify localhost:3306 and credentials; distinguish native MySQL from Docker networking. |
| Wrong schema or context startup failure | Stop; ensure test datasource URL and profile; check server/schema privileges and variables. |
| Account constraint/lock row missing | Complete the test-only post-schema initialization in setup guide; do not edit production SQL blindly. |
| JWT config/key failure | Regenerate or load the 32-byte Base64 test key privately, ensure correct session env. |
| Login 401 | Verify role, account activation, password, token expiry/revocation; log in again. |
| Business request 403 | Check role, forced password change, flags and ownership policy; do not bypass security. |
| Shipment/payment 409 | Read current status, payment state, availability and capacity; create a fresh eligible synthetic record. |
| 429 during repeated login/public/AI requests | Stop and wait for configured limiter, avoid tight request loops. |
| AI busy/unavailable | AI is disabled in standard tests; for local manual demo check Ollama/model/rate and global inference slot. |
| Lock timeout or integration failure | Inspect failed test logs and MySQL server; check concurrent processes, test isolation, fixture cleanup; rerun target then full suite. |
| Counts differ from baseline | Compare commit and test inventory; remove stale reports with clean test; do not fabricate a pass. |
| Swagger not accessible | Confirm feature flag and expected endpoint behavior. Never weaken authorization for a recruiter. |

## 10. Completion and evidence checklist

- [ ] Confirm Java and test schema/account identity.
- [ ] Confirm account-management lock and CHECK constraint.
- [ ] Full clean test succeeds with expected baseline (or updated approved baseline).
- [ ] Save non-secret test summary and current commit hash.
- [ ] Complete targeted manual workflow in a separate synthetic local database.
- [ ] Verify authorization/validation and selected state conflicts.
- [ ] Check MySQL consistency and confirm public tracking redaction.
- [ ] Use optional AI locally only if needed.
- [ ] Keep hosted smoke tests read-only and avoid credentials.
- [ ] Remove private credentials from your session and any shared exports; disable temporary bootstrap and simulation flags.

For a clean exit in PowerShell:

```powershell
Remove-Item Env:COURIER_TEST_DB_PASSWORD -ErrorAction SilentlyContinue
Remove-Item Env:COURIER_TEST_JWT_SECRET -ErrorAction SilentlyContinue
Remove-Variable securePassword,bytes -ErrorAction SilentlyContinue
```

If you used local Compose, stop it normally when finished:

```powershell
docker compose stop
```

Do not use docker compose down -v unless you intentionally want to erase the disposable volume and have verified the consequences. Test and manual demo data remain separate.

## 11. Scope and limitations

This guide preserves previous verification evidence and covers targeted reruns. It was prepared from the uploaded source snapshot, project configuration excerpts, README and earlier verified project outcomes. The source suite inventory was counted, but automated tests, SQL and hosted requests were not rerun by the author of this document. The integrity SQL is a reconstructed, read-only verification aid. Retest after a code/configuration change using the exact procedures above. Security tests are not an independent security audit; the targeted concurrency cases are not production load testing. Future versioned migrations, distributed rate limits, monitoring and backup/recovery drills remain potential hardening work rather than completed claims.
