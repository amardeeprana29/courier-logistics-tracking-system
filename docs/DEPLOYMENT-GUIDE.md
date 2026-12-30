# Deployment Guide — Courier and Logistics Tracking System

Operational runbook for the existing backend: local Docker Compose, Railway cloud hosting, security initialization, persistence, configuration, controlled release and recovery.

This guide is based on the committed configuration and verified Phase 7 handover dated 30 December 2026. The application has already been deployed; **do not redeploy, recreate the database, bootstrap an administrator again, upgrade a hosting plan, or change the working settings simply to follow this document.** Recovery and provisioning procedures are for future authorized use. No new deployment or live smoke-test run was performed while writing this guide.

Repository: [courier-logistics-tracking-system](https://github.com/amardeeprana29/courier-logistics-tracking-system) (public, branch `main`).

Related documentation: [README](../README.md), [Setup and recovery](SETUP-GUIDE.md), [Administrator accounts](ADMIN_ACCOUNT_SETUP.md), [Security](../SECURITY.md), [Architecture](ARCHITECTURE.md), [API reference](API-DOCUMENTATION.md), [Testing](TESTING-GUIDE.md).

## 1. Deployment architecture and verified baseline

The system is a backend-only Java 25 / Spring Boot 4.1.2 monolith. It uses a Dockerfile produced in Phase 7, Maven Wrapper, MySQL 8, JWT authorization and configuration through environment variables. A non-root runtime container executes the packaged Java application. Swagger is the interactive API reference, not a separate frontend. Spring AI is optional and is hosted locally only.

```mermaid
flowchart LR
    U[Browser / Postman] -->|HTTP loopback :8081| L[Local app container :8080]
    L -->|Private Compose network :3306| LM[(Local MySQL)]
    LM --> LV[(mysql-data volume)]
    L -. Optional AI profile .-> O[Ollama :11434]
    O --> OV[(ollama-data volume)]

    R[Recruiter / authorized client] -->|HTTPS| P[Railway public domain]
    P --> A[Single Java service :8080]
    A -->|Private service network :3306| M[(Railway MySQL)]
    M --> V[(mysql-volume /var/lib/mysql)]
```

| Environment | Database | App URL | Intended use |
|---|---|---|---|
| Native development | courier_logistics_db | http://localhost:8080 | Eclipse / native Spring Boot |
| Local Docker | courier_logistics_docker_db | http://localhost:8081 | Reproducible local runtime and demo |
| Automated tests | courier_logistics_test_db | Isolated test context | JUnit, Mockito and MySQL integration |
| Railway production environment | courier_logistics_cloud_db | https://courier-logistics-tracking-system-production.up.railway.app | Public low-traffic portfolio demo |

Never mix database credentials, databases or JWT signing keys between environments. Do not run the test suite against Docker demo or Railway data.

### 1.1 Phase 7 evidence (historical verification)

| Check | Recorded result |
|---|---|
| Application operations | 82 (81 registered when optional AI controller is disabled) |
| Latest local automated regression | 213/213, 19 suites, zero failures/errors/skipped |
| Packaged JAR | Approximately 89.11 MiB in the reported build |
| Local Docker persistence | Data retained after Compose down/up |
| Constrained local preflight | Tested with 480 MiB per service, 1 CPU and 192 MiB JVM heap; no observed OOM or restarts during that preflight |
| Cloud engine | MySQL 8.0.46 at the time of verification, from mysql:8.0 |
| Cloud schema | Nine tables, three enforced CHECK constraints and ACCOUNT_MANAGEMENT lock row |
| Cloud administrator | Private login 200, ADMIN role, password change completed, account administration 200 |
| Cloud endpoint/security smoke tests | 8/8 passed in the verified run |
| Cloud synthetic workflow | Bengaluru → Hyderabad, DELIVERED, seven public milestones, CASH/SUCCESS, INR 225.00, warehouse inventory zero and agent available |
| Startup / cold start | Startup about 41 seconds in the observed run; initial HTTP 502 recovered after waiting and retrying |
| Cloud features | Swagger enabled; payment simulation, AI and administrator bootstrap disabled |

These are recorded outcomes, not present uptime, a production load test, or a guarantee of future resource use.

## 2. Repository deployment inputs

| File | Purpose |
|---|---|
| Dockerfile | Builds and packages the Java application; non-root execution in runtime image |
| compose.yaml | Defines local MySQL, app, optional Ollama, network, volumes and port mapping |
| .env.example | Tracks configuration names and placeholder values only |
| .env | Private local settings; ignored by Git |
| docker/mysql/post-schema-init.sql | Environment-specific SQL to create the account-management lock and role association CHECK after Hibernate schema creation |
| src/main/resources/application.properties | App configuration mapped to COURIER_* environment variables |
| src/test/resources/application-test.properties | Dedicated test DB and JWT settings; AI and bootstrap disabled |
| mvnw.cmd / mvnw | Reproducible Maven Wrapper invocation |

The application uses Hibernate `ddl-auto=update`. It is suitable for the project's controlled demo setup, not a substitute for reviewed database migrations on a production system. Do not assume restarting the container will recreate missing manual database constraints or repair corrupted data.

## 3. Local Docker — understand the committed configuration

The committed Compose project name is `courier-logistics`.

| Service | Image / build | Network / storage | Published port | Configured memory |
|---|---|---|---|---|
| mysql | mysql:8.0 | courier-network; mysql-data → /var/lib/mysql | None | 768 MiB |
| app | courier-logistics:1.0.0, built from repository Dockerfile | courier-network | 127.0.0.1:8081 → 8080 | 1024 MiB |
| ollama | ollama/ollama:latest, optional ai profile | courier-network; ollama-data → /root/.ollama | None | No explicit cap in supplied Compose file |

The MySQL healthcheck uses `mysqladmin ping`, with a startup grace period and retries; the app depends on MySQL being healthy. Ping confirms the database server responds, not that all application-specific tables, grants and constraints exist.

The 480 MiB per-service / 192 MiB Java heap preflight was a separate verification exercise for the cloud resource envelope. These values are **not** the current committed Compose memory limits. Do not replace the committed limits to reproduce that test unless explicitly planning a controlled resource experiment.

### 3.1 Prerequisites and preflight

On Windows, with Docker Desktop running in Linux container mode:

```powershell
cd "D:\My Project\courier-logistics-tracking-system"
docker version
docker compose version
docker info --format "{{.OSType}}"
git status --short
```

Expect a working Docker server and Linux containers. Native MySQL and native Java are not required to run the already containerized application. They are needed for native development or the isolated Maven test workflow.

Open the actual existing repository. For a recovered laptop with no working copy, follow the setup guide to clone it. Do not clone over an existing local repository or overwrite an active .env file.

### 3.2 Prepare secrets once

If .env does not exist:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
git check-ignore .env
```

Expected: .env is ignored. Stop if Git would track it. Edit it privately in an editor. Generate unique, strong database application and root credentials; keep them separate. Generate a separate random 32-byte Base64 signing key in a private environment using the setup guide. Do not reuse the development, test or cloud signing key. Do not print real values into screenshots or chat.

| Compose .env variable | Local value / purpose |
|---|---|
| DOCKER_COURIER_DB_USERNAME | courier_app (existing account if volume already initialized) |
| DOCKER_COURIER_DB_PASSWORD | Private application DB password |
| DOCKER_MYSQL_ROOT_PASSWORD | Separate private MySQL root password |
| DOCKER_COURIER_JWT_SECRET | Separate private Base64-encoded random 32-byte key |
| DOCKER_COURIER_ADMIN_BOOTSTRAP_ENABLED | false normally; true only for authorized first bootstrap |
| DOCKER_COURIER_ADMIN_EMAIL | Blank normally |
| DOCKER_COURIER_ADMIN_PASSWORD | Blank normally |
| DOCKER_COURIER_PAYMENT_SIMULATION_ENABLED | false normally |
| DOCKER_COURIER_SWAGGER_ENABLED | false safe default; true only if local interactive docs desired |
| DOCKER_COURIER_AI_ENABLED | false normally; true for local optional AI mode |
| DOCKER_COURIER_AI_MODEL | qwen3:1.7b |

The committed Compose file maps these inputs to app-facing COURIER_* variables. It supplies `jdbc:mysql://mysql:3306/courier_logistics_docker_db` using the internal container DNS name. It also sets SQL logging false and the AI URL to `http://ollama:11434`. A container's localhost refers to that container, not the other service.

Validate Compose without dumping expanded secrets:

```powershell
docker compose --env-file .env config --quiet
```

Do not paste full docker compose config, docker inspect environment output, or the contents of .env into a chat/public issue.

### 3.3 Start an existing installation

If the existing database volume is initialized and .env still matches the saved DB credentials:

```powershell
docker compose --env-file .env up -d mysql app
docker compose ps
docker compose logs --tail 80 app
Invoke-RestMethod "http://localhost:8081/actuator/health"
```

Wait while MySQL and Java start. Expected health response includes `status: UP`. Review logs privately and redact anything sensitive before sharing.

If the source or Dockerfile changed intentionally, use:

```powershell
docker compose --env-file .env up -d --build mysql app
```

If changing only an approved app environment setting, use:

```powershell
docker compose --env-file .env up -d --no-build --no-deps --force-recreate app
```

A simple restart doesn't necessarily apply new container environment variables. Recreating the app has no reason to delete its separate DB volume.

Swagger UI: http://localhost:8081/swagger-ui/index.html (enabled only when the flag is true).

### 3.4 Fresh local Docker database — one-time initialization

**Skip this entire subsection for a healthy initialized volume.** MySQL image initialization variables are used during initial data-directory setup; editing them on a populated volume does not automatically change existing MySQL account passwords.

1. Keep bootstrap, AI and payment simulation disabled in private .env.
2. Start mysql and app with a build:

   ```powershell
   docker compose --env-file .env up -d --build mysql app
   docker compose ps
   Invoke-RestMethod "http://localhost:8081/actuator/health"
   ```

3. Wait until Hibernate has initialized its tables. Open MySQL within the container without exposing the database port:

   ```powershell
   docker compose exec mysql sh -c 'exec mysql --protocol=TCP -h 127.0.0.1 -u "$MYSQL_USER" -p "$MYSQL_DATABASE"'
   ```

   Enter the application DB password at the private prompt. Inspect:

   ```sql
   SELECT DATABASE(), CURRENT_USER();
   SHOW TABLES;
   SELECT CONSTRAINT_NAME, ENFORCED
   FROM information_schema.TABLE_CONSTRAINTS
   WHERE TABLE_SCHEMA=DATABASE()
     AND TABLE_NAME='user_accounts'
     AND CONSTRAINT_NAME='chk_user_account_role_association';
   ```

   Expected intended schema is courier_logistics_docker_db. If a partial initialization exists, inspect which of the role CHECK and lock row already exist; do not blindly rerun ALTER.

4. Exit the SQL shell. For a genuinely fresh database with the role constraint absent, execute the committed script once:

   ```powershell
   Get-Content .\docker\mysql\post-schema-init.sql -Raw |
       docker compose exec -T mysql sh -c 'export MYSQL_PWD=$MYSQL_PASSWORD; exec mysql --protocol=TCP -h 127.0.0.1 -u $MYSQL_USER $MYSQL_DATABASE'
   ```

   The script explicitly selects courier_logistics_docker_db, creates the lock table if needed, upserts the lock row and adds the CHECK. It is not safe to rerun the ALTER unchanged when the constraint exists.

5. Use the private SQL client to verify:

   ```sql
   SELECT DATABASE();
   SELECT lock_name FROM security_locks WHERE lock_name='ACCOUNT_MANAGEMENT';
   SELECT CONSTRAINT_NAME, ENFORCED
   FROM information_schema.TABLE_CONSTRAINTS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='user_accounts'
     AND CONSTRAINT_NAME='chk_user_account_role_association';
   ```

   Expect one lock row and ENFORCED=YES. Do not disable the CHECK or use an alternative schema to bypass failures.

6. Follow [Administrator setup](ADMIN_ACCOUNT_SETUP.md) for the one-time bootstrap. Set bootstrap=true and privately set initial email/password only for an empty, authorized database. Recreate the app, verify provisioning, then **immediately** set bootstrap=false, clear both temporary inputs and recreate again. Complete the mandatory password change, log in again, and store the new password privately. No bootstrap on an existing database.

7. Verify health, protected login and a small synthetic workflow. Use the testing guide; do not repeat the entire regression suite on the demo database.

### 3.5 Local restart, stop and persistence

```powershell
docker compose ps
docker compose stop
# Resume later:
docker compose --env-file .env up -d mysql app
```

`docker compose stop` retains containers and volumes. Normal `docker compose down` removes containers/network but retains named volumes. **Never execute docker compose down -v or docker volume rm for a database you want to retain.** Do not change the Compose project name or volume mapping unintentionally: doing so may attach a different empty volume.

To inspect resource use without printing secrets:

```powershell
docker compose ps
docker compose images
docker stats --no-stream
docker volume ls
```

The previously verified local down/up persistence test retained MySQL data. When recovering later, read the actual previously known synthetic tracking record once; do not infer persistence solely from container health.

### 3.6 Optional local Ollama profile

Local AI is optional. Prefer native Ollama on the laptop if memory is constrained, as described in the setup guide. If using the Compose profile:

```powershell
# Edit private .env first: DOCKER_COURIER_AI_ENABLED=true.
docker compose --env-file .env --profile ai up -d mysql ollama
docker compose --profile ai exec ollama ollama pull qwen3:1.7b
docker compose --profile ai exec ollama ollama list
docker compose --env-file .env --profile ai up -d --no-build --no-deps --force-recreate app
```

If the app image has not been built yet, build it first. Docker profile Ollama has separate persistent model storage and uses internal networking. Automatic model downloads are disabled by the application. AI inference permits five requests per account per minute and one concurrent inference per app instance by default. Verify an authorized read-only AI request against a real synthetic shipment; do not conclude the LLM is a source of record.

After the demo set DOCKER_COURIER_AI_ENABLED=false, recreate app, and stop the optional service:

```powershell
docker compose --env-file .env up -d --no-build --no-deps --force-recreate app
docker compose --profile ai stop ollama
```

## 4. Railway — existing hosted demonstration

### 4.1 Recorded project and service configuration

| Setting | Verified Phase 7 value |
|---|---|
| Project | courier-logistics |
| Environment | production (portfolio demo, not business production SLA) |
| Database service | mysql, official mysql:8.0; observed engine 8.0.46 |
| Database region | Singapore at deployment |
| Database volume | mysql-volume mounted at /var/lib/mysql |
| Database schema / app account | courier_logistics_cloud_db / courier_app |
| Java service | courier-logistics-tracking-system |
| Java source | GitHub repository, branch main, root Dockerfile |
| Public service | Java application over HTTPS |
| DB networking | Private internal service network; do not enable public database TCP proxy |
| Serverless | Enabled for both services at time of verification |
| Cloud JVM heap | 192 MiB maximum (recorded tuning) |
| Hikari pool | minimum idle 0; maximum pool 5; idle timeout 60,000 ms; keepalive disabled |
| Swagger / AI / payment simulation | true / false / false |
| Administrator bootstrap | false; temporary bootstrap inputs cleared |

The DB has persistent storage; the Java service is a single stateless application instance. Both services have their own resource usage and can sleep. Resource settings were measured in the previous preflight, not promised for every load pattern.

Do not change working cloud secret values to match native or Docker values. The existing cloud administrator has already been provisioned and its password changed; no emergency recovery or password reset should be repeated for documentation.

### 4.2 Deployment variable contract (app)

Railway runs the Java application container, not the complete local compose.yaml file. Its service variables use the app-facing names, not DOCKER_*.

| Variable | Cloud contract |
|---|---|
| COURIER_DB_URL | JDBC URL to private mysql service port 3306 and courier_logistics_cloud_db |
| COURIER_DB_USERNAME | Reference to DB application account, courier_app |
| COURIER_DB_PASSWORD | Reference to private DB application password |
| COURIER_JWT_SECRET | Independent 32-byte Base64 signing key, stored privately |
| COURIER_ADMIN_BOOTSTRAP_ENABLED | false |
| COURIER_ADMIN_EMAIL / COURIER_ADMIN_PASSWORD | Unset/empty normally |
| COURIER_SHOW_SQL | false |
| COURIER_PAYMENT_SIMULATION_ENABLED | false |
| COURIER_SWAGGER_ENABLED | true for the verified demo |
| COURIER_AI_ENABLED | false (set explicitly; native application property default is true) |

The standard app defaults set JWT issuer courier-logistics-tracking-system, audience courier-logistics-api and access token lifetime 900 seconds. SQL logging and error stack trace exposure remain disabled. The optional app rate-limit overrides default to 10 login requests per client IP and 300 global per limiter window as configured; do not raise them merely for public tests. AI URL/model variables are not required for the disabled cloud AI operation.

**Example private reference-variable wiring for a newly authorized deployment** (verify the service and variable names in the project's actual Variables view before applying):

```dotenv
COURIER_DB_URL=jdbc:mysql://${{mysql.RAILWAY_PRIVATE_DOMAIN}}:3306/${{mysql.MYSQL_DATABASE}}
COURIER_DB_USERNAME=${{mysql.MYSQL_USER}}
COURIER_DB_PASSWORD=${{mysql.MYSQL_PASSWORD}}
COURIER_JWT_SECRET=REPLACE_WITH_INDEPENDENT_PRIVATE_BASE64_KEY
COURIER_ADMIN_BOOTSTRAP_ENABLED=false
COURIER_SHOW_SQL=false
COURIER_PAYMENT_SIMULATION_ENABLED=false
COURIER_SWAGGER_ENABLED=true
COURIER_AI_ENABLED=false
```

The literal placeholder is never a usable signing key. This example illustrates reference syntax, not an export of the live dashboard. It assumes the DB service is named mysql and has the listed initialization variables. If the service exposes different reference keys, select the actual private references. Do not use a public DB URL or TCP proxy. Railway's [variables reference](https://docs.railway.com/variables/reference) and [private-network guidance](https://docs.railway.com/platform/best-practices) explain the syntax and connectivity rules.

### 4.3 Resource-conscious settings

The prior cloud verification used a small Java heap and a pool that can become completely idle. The following are the intended Spring property values:

```properties
spring.datasource.hikari.minimum-idle=0
spring.datasource.hikari.maximum-pool-size=5
spring.datasource.hikari.idle-timeout=60000
spring.datasource.hikari.keepalive-time=0
```

Preserve the current working dashboard settings. If reproducing the configuration in a new authorized environment, one way to supply the properties without changing source is an environment variable `SPRING_APPLICATION_JSON` with the following compact JSON (merge into any existing configuration, do not overwrite unrelated settings):

```json
{"spring":{"datasource":{"hikari":{"minimum-idle":0,"maximum-pool-size":5,"idle-timeout":60000,"keepalive-time":0}}}}
```

An example JVM maximum-heap option is `JAVA_TOOL_OPTIONS=-Xmx192m`; retain any required existing JVM options rather than replacing them blindly. Heap is not the entire Java process memory footprint. Monitor memory, restarts, heap, threads, connections and DB storage in the provider dashboard. Treat the prior 480 MiB/1 CPU preflight as evidence for that test, not a guarantee for continuous traffic.

### 4.4 Fresh cloud recreation (only if needed and authorized)

This is a future recovery checklist, not an instruction to recreate the current working demo.

1. Restore the exact known-good Git commit and confirm the repository's Dockerfile is present. Keep private config out of Git. For a new service select the GitHub repository/main and use the root Dockerfile.
2. Create a MySQL service based on mysql:8.0, in the same project/environment as the Java service. Prefer compatible versions and a dedicated database. Configure MYSQL_DATABASE=courier_logistics_cloud_db, MYSQL_USER=courier_app and separate private MYSQL_PASSWORD/MYSQL_ROOT_PASSWORD values for a fresh volume.
3. Mount a persistent volume at /var/lib/mysql. If recovering an existing volume or backup, verify identity and credential compatibility; do **not** run fresh initialization against a volume containing data. Do not publish a MySQL port.
4. Configure the Java service using private variable references and a unique JWT key. Keep bootstrap, AI and payment simulation disabled before the first app start. Use the existing lightweight JVM and pool tuning. Confirm the Dockerfile build in deployment logs.
5. Configure the Java service's public HTTPS domain to reach the app's container port **8080**. If using an injected PORT or healthcheck configuration, make sure its target agrees with the port Spring actually listens on; an arbitrary PORT variable alone does not change this repository's Spring port. Use /actuator/health as the healthcheck path if configuring a deployment check, with enough startup time for DB and Java. Existing settings should remain unchanged.
6. Wait for MySQL and the Java application to start; review logs privately. Hibernate should create application tables on a genuinely new schema. Do not expose database details in health output.
7. Initialize the new DB's required security schema (section 4.5), then use the administrator guide for authorized first bootstrap. Disable and clear bootstrap variables immediately afterwards and complete password change.
8. Check health and public tracking. For a new empty database a previous synthetic tracking number will not exist until synthetic data is restored or a new demo workflow is completed. Never copy real personal data to public portfolio hosting. Record the new verified demo URL and data only after verifying it.
9. Confirm DB private networking, persistence, current plan/usage, serverless settings, and feature flags. Save safe verification evidence. If the domain changes, update README and public links in all docs after approval.

Official provider instructions: [Dockerfile builds](https://docs.railway.com/builds/dockerfiles), [healthchecks](https://docs.railway.com/deployments/healthchecks), [persistent volumes](https://docs.railway.com/volumes).

### 4.5 Cloud schema initialization — new empty database only

Do not run the existing Docker script unchanged: it contains `USE courier_logistics_docker_db;`. Use an authorized private MySQL console or private-shell access to the MySQL service (never enable public TCP access solely to execute SQL). Railway service UI/access availability can change; use the official private access workflow for the actual account.

First inspect:

```sql
SELECT DATABASE(), CURRENT_USER();
SHOW TABLES;
SELECT CONSTRAINT_NAME, TABLE_NAME, ENFORCED
FROM information_schema.TABLE_CONSTRAINTS
WHERE TABLE_SCHEMA=DATABASE() AND CONSTRAINT_TYPE='CHECK';
```

Select and verify `courier_logistics_cloud_db`. In a freshly initialized cloud schema, apply the reviewed equivalent of the committed lock and role CHECK definitions:

```sql
USE courier_logistics_cloud_db;
SELECT DATABASE();

CREATE TABLE IF NOT EXISTS security_locks (
    lock_name VARCHAR(50) NOT NULL,
    PRIMARY KEY (lock_name)
) ENGINE=InnoDB
DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO security_locks (lock_name)
VALUES ('ACCOUNT_MANAGEMENT')
ON DUPLICATE KEY UPDATE lock_name = 'ACCOUNT_MANAGEMENT';

-- Run only if this named CHECK is absent in this schema.
ALTER TABLE user_accounts
ADD CONSTRAINT chk_user_account_role_association
CHECK (
    (role IN ('ADMIN', 'OPERATIONS_MANAGER')
        AND customer_id IS NULL AND delivery_agent_id IS NULL)
    OR (role = 'CUSTOMER'
        AND customer_id IS NOT NULL AND delivery_agent_id IS NULL)
    OR (role = 'DELIVERY_AGENT'
        AND customer_id IS NULL AND delivery_agent_id IS NOT NULL)
);
```

Use the same verified schema initialization logic for this one environment only. A failed constraint addition is a reason to inspect data/schema, not to drop constraints or disable verification.

Check that the ACCOUNT_MANAGEMENT row exists and the named role CHECK is enforced. The historical cloud schema reported three enforced CHECK constraints total; inspect the actual complete schema instead of inventing the other names or recreating them blindly.

```sql
SELECT lock_name FROM security_locks WHERE lock_name='ACCOUNT_MANAGEMENT';

SELECT TABLE_NAME, CONSTRAINT_NAME, ENFORCED
FROM information_schema.TABLE_CONSTRAINTS
WHERE TABLE_SCHEMA=DATABASE() AND CONSTRAINT_TYPE='CHECK'
ORDER BY TABLE_NAME, CONSTRAINT_NAME;

SELECT COUNT(*) AS table_count
FROM information_schema.TABLES
WHERE TABLE_SCHEMA=DATABASE() AND TABLE_TYPE='BASE TABLE';
```

On the verified baseline nine tables existed. Keep bootstrap disabled until this stage passes. The original cloud administrator was already provisioned and rotated; do not repeat initialization on that deployment.

## 5. Hosted links, cold start and smoke checks

| Resource | Verified project URL |
|---|---|
| Health | [Health endpoint](https://courier-logistics-tracking-system-production.up.railway.app/actuator/health) |
| Swagger | [Swagger UI](https://courier-logistics-tracking-system-production.up.railway.app/swagger-ui/index.html) |
| OpenAPI JSON | [API specification](https://courier-logistics-tracking-system-production.up.railway.app/v3/api-docs) |
| Public synthetic shipment | [CLTS-20261230-50747F83E77B](https://courier-logistics-tracking-system-production.up.railway.app/api/public/tracking/CLTS-20261230-50747F83E77B) |

The prior public tracking demonstration used synthetic data. It returned DELIVERED with seven status milestones and only permitted public fields. The protected payment and account APIs are not public demonstration links.

### 5.1 Wake the demo before an interview

A sleeping app/database may need time to start. Open health once first, then wait if the provider returns a transient startup error. About 41 seconds was observed in Phase 7; timing can vary. Do not use continuous keepalive pings or automation to defeat sleeping.

PowerShell:

```powershell
$base = "https://courier-logistics-tracking-system-production.up.railway.app"
Invoke-RestMethod "$base/actuator/health" -TimeoutSec 90
```

If startup temporarily fails, wait roughly 45–60 seconds, retry once, and inspect the Railway dashboard if the retry fails.

```powershell
Invoke-RestMethod "$base/api/public/tracking/CLTS-20261230-50747F83E77B" -TimeoutSec 90
```

Expected, if the previously verified deployment and data still exist: health UP; public tracking status DELIVERED, seven milestones. Do not share logs with credentials. If the service is paused due to quota/plan constraints, repeated health requests will not solve it. Use the local Docker fallback.

### 5.2 Targeted read-only deployment validation

| Check | Expected when configured as verified |
|---|---|
| GET /actuator/health | 200, status UP |
| GET /swagger-ui/index.html | 200 (Swagger enabled) |
| GET /v3/api-docs | 200 (Swagger enabled) |
| GET /api/public/tracking/{known demo trackingNo} | 200, privacy-safe tracking envelope |
| Protected GET /api/shipments without token | 401 |
| Protected GET /actuator/info without token | 401 |
| GET /api/public/tracking/{unknown synthetic number} | 404 |

Use only one or two targeted public reads when preparing an interview; no rate-limit testing, destructive changes or load testing against the cloud. The historical eight cloud smoke checks and private admin verification were performed earlier. The table above is a suggested recovery validation, not an assertion that these exact requests were freshly run.

### 5.3 Monthly limits and continuing availability

At the verified December 30 handover, the user's workspace was using the initial 30-day/$5 trial allocation; transition to a recurring Free plan had not been checked in the account. The public [Railway Free plan documentation](https://docs.railway.com/pricing/free-plan) currently describes a $0 subscription with $5 included usage per billing cycle, sleeping services, up to three services in one project, and a 0.5 GB volume. Resource usage includes compute, network egress and storage; depleted allowance can stop the services until the next cycle or an upgrade. Plan rules may change. **Verify the actual workspace plan, credit balance, storage and quota in its dashboard; documentation does not establish eligibility or remaining credit for this particular account.** Never promise free permanent hosting or 24/7 uptime.

- Review usage when needed and before sharing the link.
- Avoid constant polling / external keepalive systems. The independent app and DB services need to idle for cost control.
- Keep the cloud AI off, avoid unnecessary background work, preserve the tested pool settings and keep data tiny/synthetic.
- Do not add paid services, enter a payment card or upgrade without the owner's explicit approval.
- If sleeping, wake once before the demo. If suspended or exhausted, use local Docker, repository documentation and recorded demo evidence as fallback.
- Check plan information in [Railway pricing](https://docs.railway.com/pricing) and [serverless documentation](https://docs.railway.com/deployments/serverless).

## 6. Persistence, backup and recovery

### 6.1 Local Docker data

The named MySQL volume is the source of persisted local demo data. The application image or Git repository is not a database backup. A volume preserves data across normal app/container recreation but does not protect against accidental deletion, laptop failure, corruption or incompatible schema changes.

To create an optional private logical backup of a working **local Docker demo** database, first confirm correct project and schema. Do not pause/delete the volume. Backups contain account password hashes and potentially private data even if the demonstration is synthetic; keep them encrypted/restricted and outside the repository. Do not send them to the recruiter or commit them.

The following PowerShell workflow creates a temporary MySQL dump inside the container, copies bytes directly with Compose, and removes the temporary copy after the local file is verified. It does not print the password or dump contents.

```powershell
$backupDir = Join-Path $env:USERPROFILE "PrivateCourierBackups"
New-Item -ItemType Directory -Force -Path $backupDir | Out-Null
$backup = Join-Path $backupDir ("courier-docker-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".sql")

docker compose exec -T mysql sh -c 'umask 077; export MYSQL_PWD="$MYSQL_PASSWORD"; mysqldump --protocol=TCP -h 127.0.0.1 -u "$MYSQL_USER" --single-transaction --quick --no-tablespaces --set-gtid-purged=OFF "$MYSQL_DATABASE" > /tmp/courier-backup.sql'
if ($LASTEXITCODE -ne 0) { throw "Database dump failed. Inspect the private error; do not treat the temporary file as a backup." }

docker compose cp mysql:/tmp/courier-backup.sql "$backup"
if ($LASTEXITCODE -ne 0 -or -not (Test-Path $backup) -or (Get-Item $backup).Length -eq 0) {
    throw "Backup copy failed or is empty. Investigate before deleting the temporary file."
}
Get-Item $backup | Select-Object Name,Length,LastWriteTime
Get-FileHash $backup -Algorithm SHA256
docker compose exec -T mysql rm -f /tmp/courier-backup.sql
```

This is an optional procedure, not a backup taken during documentation. The normal database account must have the necessary dump permissions. A consistent transactional dump assumes no concurrent schema changes. On shared machines restrict filesystem permissions; the folder name alone is not encryption. Backup success is not established until tested in a separate restored schema.

For restore:
1. Verify the backup source/schema, hash, date, and protect the original.
2. Use a **new isolated** MySQL 8 instance/schema and compatible application commit, not the active working database.
3. Inspect the dump for schema directives, privileges and identity before import; use the appropriate private mysql client/Workbench import workflow with credentials supplied at a prompt. Do not blindly pipe into a live schema (SQL dumps may include DROP TABLE statements).
4. Restore and validate the schema constraints, lock row, grants and data; configure the restored app with its correct independent credentials/key and bootstrap disabled. Avoid importing private data to public hosting.
5. Run local health, targeted authorized read, shipment consistency and synthetic public tracking checks. Only after review plan any cutover.

### 6.2 Railway volume and backup

The cloud MySQL persistent volume was mounted at /var/lib/mysql. Preserve it through app rebuilds; do not delete the MySQL service or detach/delete the volume during troubleshooting. Volume size, backup features and retention depend on the actual plan. Check the service's volume and backup settings, then use an available provider backup or authorized logical backup over the private network. A logical backup created in a container without copying it out is not durable.

Provider backup procedures: [Railway volume backups](https://docs.railway.com/volumes/backups). Verify plan support and restore into a separate service where feasible rather than replacing the working cloud database. Do not perform a restore until the owner confirms the target and the data being overwritten. Export sensitive data only to an approved private location; never expose the DB for backup convenience.

The earlier evidence confirmed local down/up persistence, and cloud schema/volume association and workflow. A new cloud sleep/wake persistence check can be done once by reading the known synthetic tracking record after a natural wake; no destructive proof or repeated wake requests are needed. Backup recovery was not certified in the earlier deployment.

### 6.3 Recovery decision tree

```mermaid
flowchart TD
    A[Health/API not responding] --> B{Which environment?}
    B -->|Local Docker| C[Check Docker running, Compose ps and logs]
    B -->|Railway| D[Check plan, service status, cold start and deployment logs]
    C --> E{DB volume and schema correct?}
    D --> E
    E -->|Yes| F[Check credentials, private network, app port and feature flags]
    E -->|No or unknown| G[Stop destructive changes; verify intended volume and backup]
    F --> H[Restart/redeploy only when necessary and authorized]
    G --> I[Plan isolated restore and verification]
    H --> J[Health and one known synthetic tracking read]
    I --> J
```

## 7. Release and rollback

The repository is public and the Railway app is connected to the GitHub main branch. A push may initiate a new deployment depending on current service settings. Treat publication as a release action, not a harmless documentation edit.

### 7.1 Before any release

- Confirm the approved change and exact files; avoid unrelated source/config changes.
- Verify `git status --short`, `git diff` and staged file list; ensure .env, passwords, keys, JWTs, database exports and local generated logs are not tracked.
- For Java/config changes only, use the isolated test profile per testing guide, confirm the clean regression, and build locally. The earlier baseline is 213/213. A documentation-only change need not duplicate the entire regression run.
- Preserve known-good commit hash, active config names (not secrets), volume identity and private backup where appropriate.
- Confirm public demo flags remain Swagger=true, AI=false, payment simulation=false, bootstrap=false.
- Never commit or push on the user's behalf without approval.

### 7.2 Deploy an approved code change

1. After explicit approval, commit the exact reviewed files and push to the approved branch through the usual Git workflow.
2. Inspect the service deployment state and logs; confirm expected build/Dockerfile and commit. No secrets in logs shared publicly.
3. Wait for app/database startup; verify health and a known synthetic tracking read. Check authorized API role behavior privately only if relevant to the change.
4. Check memory/restarts, resource usage and DB volume attachment. Record deployed commit and result if needed.

No change to code, GitHub, Railway or public data is necessary to complete this documentation phase. A documentation-only change may still trigger a deployment; check current service source/trigger settings before an approved push.

### 7.3 Roll back carefully

If release fails, identify whether the failure is app build, environment variables, database credentials, health, schema change, or plan limits. Prefer restoring the last known-good application deployment/commit when compatible with current DB schema. Application rollback alone does not undo Hibernate schema changes or recover erased data. Do not roll back a database volume without an explicit recovery plan and backup review. Verify after any approved rollback. Never disable security just to make the health check or demo succeed.

## 8. Troubleshooting and operational checks

| Symptom | Most useful check / response |
|---|---|
| Local Docker not responding | Start Desktop, run docker version, ensure Linux containers and adequate memory |
| Docker app port occupied | Check existing listener on 8081; avoid running duplicate app; keep intended loopback binding |
| MySQL not healthy | docker compose ps/logs; wait for initial setup; check volume, storage, correct credentials |
| Access denied after editing .env | Existing initialized DB does not get new passwords from changing initialization variables; use the correct saved credentials or authorized credential rotation |
| App cannot connect to DB | Docker uses mysql:3306, Railway uses private service hostname; not localhost; verify schema, account grant and matching secret |
| Health 502/cold start in Railway | Wake once, wait about 45–60 seconds then retry; check service status, logs, plan and port rather than constant requests |
| Cloud service stopped / quota exhausted | Verify account usage/subscription; use local fallback; do not upgrade without approval |
| MySQL table count/constraints wrong | Confirm correct volume and schema, initialized tables and required lock/CHECK; do not reinitialize a healthy database |
| Recreated app has wrong flags | Verify environment values privately and recreate/redeploy app only when authorized |
| Protected Swagger request 401 | Supply authorized local/private JWT, or log in again; docs are not authorization |
| Swagger UI not reachable | Verify COURIER_SWAGGER_ENABLED and /swagger-ui/index.html path, service routing and security |
| Public tracking 404 | Verify exact synthetic tracking number, correct environment and record persistence; no search over real customer data |
| Agent/customer forbidden action 403/404 | Verify role, password-change flag, ownership and assignments; do not alter security |
| Low memory or container restarts | Inspect actual process/container memory, database resources and deployment logs; keep AI disabled in cloud |
| DB won't go idle | Check pool minimum-idle, keepalive, idle-timeout, monitoring/polling and active connections; do not spin up keepalive traffic |
| Suspected accidental deletions | Stop changes, preserve current volume and backup metadata; recover in isolation; do not run down -v |
| AI endpoint missing/cloud disabled | Expected for Railway; use local configured AI demo instead |

## 9. Future hosting migration (not implemented)

Current Railway hosting is suitable for a small recruiter-facing demonstration, not a guaranteed production platform. If a future approved migration becomes necessary because of plan/latency/capacity constraints:

1. Identify requirements: budget, uptime, region, Java 25 container support, HTTPS, MySQL compatibility, private networking, persistent storage, backups and restore, secret management, and observability.
2. Retain the existing Dockerfile and app-facing COURIER_* variable contract. No need for frontend, microservices, Kubernetes, Kafka, Redis or a new payment gateway.
3. Provision a new isolated target with private MySQL and persistent volume, independent credentials and JWT key; test using synthetic data.
4. Use approved schema migration/backup and restore procedures. For a real production environment, replace reliance on Hibernate update with reviewed versioned migrations and add backup/recovery testing, secure transport/proxy/forwarding, monitoring, distributed rate limits if scaled, and a security review.
5. Benchmark resource use and controlled performance; verify the full relevant isolated regression and smoke tests. Avoid claiming 24/7 reliability until operational evidence exists.
6. Cut over only after authorization, update DNS/links and verify public tracking and security, then decommission the old hosting/volume only after backup and explicit approval.

Do not implement any of this migration work during portfolio documentation.

## 10. Operational checklist

**Before an interview**

- [ ] Check Railway dashboard plan/usage and domain if needed.
- [ ] Wake the health endpoint once; wait and retry if cold-starting.
- [ ] Check known synthetic public tracking and open Swagger.
- [ ] Prepare local Docker fallback; know the local URL and private role demo accounts.
- [ ] Do not share admin credentials, keys, tokens, DB access or real records.
- [ ] Present cloud AI as disabled; show AI locally only if useful.

**After an interview or diagnostic session**

- [ ] Stop local containers with docker compose stop if no longer needed.
- [ ] Stop optional Ollama and restore its app feature flag to false if enabled.
- [ ] Clear private Postman token values where appropriate; never export populated environments.
- [ ] Keep bootstrap and simulation off in public hosting.
- [ ] Let Railway services sleep naturally; do not use constant keepalive traffic.

**Verified vs suggested:** The historical test counts, service names, resource settings, public links, demo shipment and deployment outcomes come from the Phase 7 handover and committed configuration. The fresh provisioning, backup, restore and migration instructions are recovery procedures, not newly tested operations. Provider documentation describes general account capabilities, not confirmed current status of this user's workspace. No live provider dashboard, app deployment, database write, plan change, source modification or Git push was performed while producing this guide.
