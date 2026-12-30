# Setup and Recovery Guide — Courier and Logistics Tracking System

This guide makes the existing Java 25 / Spring Boot 4.1.2 backend reproducible on a Windows computer, including after an operating-system reinstall. Use it for everyday startup, a clean installation, isolated automated testing, and optional local AI demonstrations.

For a quick project overview, see the [README](../README.md). Use the [administrator setup guide](ADMIN_ACCOUNT_SETUP.md) for all account provisioning and password workflows, and the [security guide](../SECURITY.md) for authentication, roles and secret handling. Cloud deployment and the full interview walkthrough are covered separately.

The commands and environment variable names below are based on the committed configuration supplied on 30 December 2026: `.env.example`, `compose.yaml`, `src/main/resources/application.properties`, `src/test/resources/application-test.properties` and `docker/mysql/post-schema-init.sql`. The project previously passed 213 automated tests across 19 suites, and its Docker and Railway environments were verified. This document is a recovery procedure, not a claim of a newly performed end-to-end installation.

## 1. Choose the correct environment

| Mode | Database | Application URL | When to use |
| --- | --- | --- | --- |
| Native development | `courier_logistics_db` on local MySQL, port 3306 | http://localhost:8080 | Java/Eclipse development and debugging |
| Local Docker | `courier_logistics_docker_db` on Compose's private MySQL service | http://localhost:8081 | Reproducible local demo without native MySQL |
| Automated tests | `courier_logistics_test_db` on local MySQL, port 3306 | Isolated test context | JUnit, Mockito and MySQL integration tests |
| Railway | `courier_logistics_cloud_db` on private MySQL | HTTPS URL in the README | Hosted portfolio demonstration only |

The databases, accounts, passwords and JWT signing keys must remain separate. Do not target development, Docker or cloud data when running the automated test suite. Docker maps container port 8080 to host loopback port 8081; the containerized MySQL port is not published. Ollama uses port 11434 on native Windows or the internal `ollama` host in Compose.

**Existing working installation?** Skip installation, database creation, schema initialization and first-admin bootstrap. Use the normal startup procedures in Sections 4.4 or 5.4. Never reset a persistent database merely because the application was stopped.

## 2. Fresh laptop installation checklist

Install only the tools appropriate to the chosen mode. Download from official sources and choose compatible Windows x64 releases. The previously verified local versions include Java 25 and MySQL 8.0.46; use a supported Java 25 patch and MySQL 8.0 release for reproducibility. Do not silently upgrade to a different major database or Java version.

| Tool | Purpose | Official download or guide |
| --- | --- | --- |
| Git for Windows | Clone, update and version-control the project | [Git for Windows](https://git-scm.com/download/win) |
| JDK 25 (not JRE only) | Native builds, Eclipse and automated tests | [Eclipse Temurin JDK 25](https://adoptium.net/temurin/releases/?variant=openjdk25) |
| Eclipse IDE | Native Java/Maven development | [Eclipse packages](https://www.eclipse.org/downloads/packages/) |
| MySQL Community Server 8.0 | Native development and isolated testing | [MySQL 8.0 downloads](https://dev.mysql.com/downloads/mysql/8.0.html) |
| MySQL Workbench | SQL checks and local backup/restore | [MySQL Workbench](https://dev.mysql.com/downloads/workbench/) |
| Postman | API requests, JWT and manual workflow verification | [Postman Desktop](https://www.postman.com/downloads/) |
| WSL 2 | Docker Desktop's Linux container backend | [Microsoft WSL installation](https://learn.microsoft.com/windows/wsl/install) |
| Docker Desktop | Local app and MySQL containers | [Docker Desktop for Windows](https://docs.docker.com/desktop/setup/install/windows-install/) |
| Ollama (optional) | Run the local AI model | [Ollama for Windows](https://ollama.com/download/windows) |
| Qwen3 1.7B (optional) | Local AI demonstration model | [Ollama model page](https://ollama.com/library/qwen3%3A1.7b) |

### 2.1 Install and verify Java, Git and MySQL

1. Install Git and the JDK 25 x64 package. Make sure the JDK is available on PATH and set `JAVA_HOME` to the actual installed JDK directory (not its `bin` subdirectory). Open a new PowerShell after changing environment settings.
2. Install MySQL 8.0 using the normal Windows setup process, choose a unique database administrator password, run MySQL as a Windows service and keep local port 3306. Install Workbench and verify an authorized local connection. Keep the database reachable locally only.
3. Install Eclipse (Java Developers or Enterprise Java and Web Developers) if source editing/debugging is required, and Postman Desktop for API testing.
4. Maven does not need a separate installation for this repository; use the committed Maven Wrapper.

Verify from PowerShell:

```powershell
git --version
java -version
javac -version
$env:JAVA_HOME
Get-Service *mysql*
Test-NetConnection localhost -Port 3306
```

Expected: Java and javac report version 25; the selected MySQL Windows service is running, and TCP port 3306 is reachable. If a MySQL service is stopped, start the actual service name shown by PowerShell (for example `Start-Service -Name MySQL80` in an administrator session only if the service is named MySQL80).

### 2.2 Install WSL 2 and Docker Desktop (Docker mode)

Check the supported Windows build, hardware virtualization and Docker Desktop prerequisites in the official installation guide. If WSL is not installed, open **administrator PowerShell**:

```powershell
wsl --install
```

Restart Windows if prompted. If WSL is already installed, do not reinstall it; update and check it:

```powershell
wsl --update
wsl --status
wsl --list --verbose
```

Install Docker Desktop using its Windows x64 installer, selecting the WSL 2 backend. Start Docker Desktop and wait for its engine to be ready.

```powershell
docker version
docker compose version
docker info
```

The server portion of `docker version` should respond. The project is designed for Linux containers. Native MySQL is not needed for Docker-only operation.

On memory-constrained hardware, use one application mode at a time. The committed Compose file limits MySQL to 768 MiB and the app to 1024 MiB; the optional Ollama service needs additional memory. Close other heavy applications before an AI demo. Do not change the committed resource limits merely to match the separate Railway deployment settings.

## 3. Obtain the project and protect credentials

### 3.1 Clone a fresh working copy

For a new computer, select your own project location. The project's existing Windows location is shown below; use it only if appropriate.

```powershell
New-Item -ItemType Directory -Force -Path "D:\My Project"
Set-Location "D:\My Project"
git clone https://github.com/amardeeprana29/courier-logistics-tracking-system.git
Set-Location ".\courier-logistics-tracking-system"
git status --short
git branch --show-current
git remote -v
.\mvnw.cmd -version
```

Expected branch: `main`. Maven Wrapper must report Java 25 for native builds. If the repository already exists, enter it instead of cloning again. Review local changes before fetching or pulling; never overwrite uncommitted work. Cloning the public repository does not require a GitHub SSH key; for future authenticated pushes, configure your own GitHub authentication using the [official SSH guide](https://docs.github.com/en/authentication/connecting-to-github-with-ssh). Store SSH private keys securely; do not publish them.

### 3.2 Secret rules

- Keep the native development, test, Docker and cloud credentials independent.
- JWT signing secrets must be Base64 strings representing 32 cryptographically random bytes. Do not use human-readable example keys, passwords or one shared signing key.
- Store recoverable credentials in a trusted password manager or protected backup. Preserve them across normal restarts; generating a new signing key invalidates existing tokens.
- Native PowerShell examples set credentials for the current session only. Set them again after opening a new terminal or restarting Windows. A running Eclipse process does not automatically receive environment variables set in a separate terminal.
- Docker reads the private `.env`; native Spring Boot does not automatically read that Compose file.
- Do not commit `.env`, SQL backups, Postman secrets, JWTs, real administrator credentials, or screenshots containing sensitive information. Do not run commands that print an expanded Compose configuration.
- When creating a new random signing key, use a trusted secret manager or generate one locally with PowerShell. The following helper functions keep secret values out of command history and do not print them when their output is assigned to a variable:

```powershell
function Read-PrivateText([string]$Prompt) {
    $secure = Read-Host $Prompt -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try {
        [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
    }
    finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
        $secure.Dispose()
    }
}

function New-RandomBase64 {
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try {
        $rng.GetBytes($bytes)
        [Convert]::ToBase64String($bytes)
    }
    finally {
        $rng.Dispose()
        [Array]::Clear($bytes, 0, $bytes.Length)
    }
}
```

For a fresh native setup, create a distinct JWT secret and store it privately for recovery. One way is to assign `$newJwtSecret = New-RandomBase64`, then transfer that value into your trusted password manager using a private, unrecorded session. If the clipboard is used, disable clipboard history/sync, clear it after transferring, and remove the variable. Never display or share the secret in a terminal recording, chat or screenshot. For an existing application, retrieve the previously saved secret rather than generate another.

## 4. Native Windows development

### 4.1 Create the native database only on a fresh installation

Open MySQL Workbench as an authorized local database administrator. Create a dedicated development database user (the following name, `courier_dev`, is a recommended example, not a required name). If a working development user already exists, retain it. Replace the password placeholder privately before running the statements.

```sql
CREATE DATABASE IF NOT EXISTS courier_logistics_db
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'courier_dev'@'localhost'
    IDENTIFIED BY '<unique development database password>';

GRANT ALL PRIVILEGES ON courier_logistics_db.*
    TO 'courier_dev'@'localhost';

SHOW GRANTS FOR 'courier_dev'@'localhost';
```

The grant is limited to the development schema; no global administration rights are required by the application. If the account already exists, `CREATE USER IF NOT EXISTS` does not reset its password. Use its existing credentials or follow a separate authorized reset. Save the password in the private password manager. Do not save a credential-filled SQL script in the repository.

### 4.2 Configure and start with bootstrap disabled

In PowerShell at the project root, define the helper from Section 3.2 and set the actual development values. If using an existing configuration, use the stored credentials.

```powershell
Set-Location "D:\My Project\courier-logistics-tracking-system"

$env:COURIER_DB_URL = "jdbc:mysql://localhost:3306/courier_logistics_db"
$env:COURIER_DB_USERNAME = "courier_dev"  # or your existing dedicated user
$env:COURIER_DB_PASSWORD = Read-PrivateText "Development database password"
$env:COURIER_JWT_SECRET = Read-PrivateText "Development JWT signing secret"

$env:COURIER_ADMIN_BOOTSTRAP_ENABLED = "false"
Remove-Item Env:COURIER_ADMIN_EMAIL -ErrorAction SilentlyContinue
Remove-Item Env:COURIER_ADMIN_PASSWORD -ErrorAction SilentlyContinue
$env:COURIER_SHOW_SQL = "false"
$env:COURIER_PAYMENT_SIMULATION_ENABLED = "false"
$env:COURIER_SWAGGER_ENABLED = "true"
$env:COURIER_AI_ENABLED = "false"

.\mvnw.cmd spring-boot:run
```

By default, the native application enables AI unless explicitly disabled; this guide disables it for ordinary operation. Swagger is disabled by default in the configuration, so set it deliberately for a local API demo.

Leave the application running and use a second terminal to check:

```powershell
Invoke-RestMethod "http://localhost:8080/actuator/health"
```

Expected: `status : UP`. Open http://localhost:8080/swagger-ui/index.html to view the API contract when Swagger is enabled. Protected endpoints still require a valid JWT and appropriate permissions.

### 4.3 Initialize security schema and first administrator (fresh schema only)

Hibernate uses `ddl-auto=update` and creates the tables on application startup. The account-management lock row and role CHECK constraint require the existing initialization procedure. After the tables are created:

1. Stop the app with Ctrl+C. Leave local MySQL running.
2. In Workbench, confirm that you are connected to the **native development** database. Run these checks:

```sql
USE courier_logistics_db;
SELECT DATABASE();

SELECT TABLE_NAME
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
ORDER BY TABLE_NAME;

SELECT CONSTRAINT_NAME, CONSTRAINT_TYPE
FROM information_schema.TABLE_CONSTRAINTS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'user_accounts'
  AND CONSTRAINT_NAME = 'chk_user_account_role_association';
```

3. For a fresh schema where that role constraint is absent, open the committed `docker/mysql/post-schema-init.sql` in Workbench. In an **unsaved working copy only**, replace its first line from `USE courier_logistics_docker_db;` to `USE courier_logistics_db;`. Check the target schema again, then execute the script against the development database. Do not edit or commit the original Docker script. It creates the security lock table if needed, inserts the `ACCOUNT_MANAGEMENT` lock row, and adds the role association constraint. If the constraint already exists but the lock row is missing, apply only the lock-table/lock-row portion after confirming the schema; don't run the ALTER again. If initialization fails or a partial initialization is detected, investigate the precise error instead of rerunning blindly.
4. Verify:

```sql
USE courier_logistics_db;
SELECT lock_name FROM security_locks
WHERE lock_name = 'ACCOUNT_MANAGEMENT';

SELECT CONSTRAINT_NAME, ENFORCED
FROM information_schema.TABLE_CONSTRAINTS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'user_accounts'
  AND CONSTRAINT_NAME = 'chk_user_account_role_association';

SELECT COUNT(*) AS total_accounts FROM user_accounts;
```

Expected: one account-management lock row and an enforced CHECK constraint. A brand-new installation has no accounts before bootstrap. The application's final schema contains nine business/security tables: customers, delivery_agents, warehouses, shipments, packages, payments, tracking_history, user_accounts and security_locks.

5. Only for an empty, initialized account table, follow the native first-administrator steps in [ADMIN_ACCOUNT_SETUP.md](ADMIN_ACCOUNT_SETUP.md). Enable bootstrap temporarily, configure private initial credentials, start and verify provisioning, stop, disable bootstrap, clear both temporary credential variables, and restart. Log in using `POST /api/auth/login`, change the temporary password using `PATCH /api/auth/change-password`, log in again, and verify `GET /api/auth/me`.
6. Do not use bootstrap to reset an existing account. On an existing schema with accounts, use normal login or the authorized account reset workflow.

### 4.4 Routine native startup (after a day or a month)

1. Start the MySQL Windows service if needed. Verify port 3306.
2. Enter the repository and configure the existing development database/JWT values as in Section 4.2. Keep bootstrap and AI disabled, and enable Swagger if desired.
3. Run `.\mvnw.cmd spring-boot:run` (or start the application from the correctly configured Eclipse run configuration).
4. Check `http://localhost:8080/actuator/health` and Swagger. Login privately with an existing account; do not reuse a stale access token. Stop the application with Ctrl+C when done.

Do not repeat database creation, schema initialization or administrator bootstrap after every restart.

### 4.5 Eclipse recovery

- In Eclipse, choose **File → Import → Maven → Existing Maven Projects**, select the checkout containing `pom.xml`, and finish importing.
- Configure Java 25 as the installed JDK for the project and application launch. Use Maven → Update Project if dependencies do not resolve; ensure Eclipse's compiler supports Java 25.
- If Lombok-generated members are unresolved only inside Eclipse while Maven compiles, follow [Lombok's official Eclipse setup](https://projectlombok.org/setup/eclipse) for the Eclipse installation, fully quit and reopen Eclipse, and refresh the project. Do not remove Lombok annotations or alter working source just to silence an IDE issue.
- Run `com.courier.logistics.CourierLogisticsTrackingSystemApplication` as a Java application (or Spring Boot App if Spring Tools is installed). In its Run Configuration, provide the correct environment variables from Section 4.2. Keep secrets out of shared or committed launch configurations. Prefer the terminal method if secret handling in Eclipse is uncertain.
- Maven Wrapper from PowerShell is the reproducible build/test path; Eclipse is an optional development interface.
- Do not start an Eclipse instance and a Maven instance simultaneously on port 8080.

## 5. Docker Compose

### 5.1 Fresh Docker setup and private environment

Start Docker Desktop, enter the repository root, and inspect the committed `.env.example`. To create a **new** private configuration (never overwrite an existing `.env`), define `New-RandomBase64` from Section 3.2 and run:

```powershell
Set-Location "D:\My Project\courier-logistics-tracking-system"

if (Test-Path .env) {
    throw "Existing .env found; preserve it and use the existing credentials."
}

$template = Get-Content .env.example -Raw
$template = $template.Replace("REPLACE_WITH_DATABASE_PASSWORD", (New-RandomBase64))
$template = $template.Replace("REPLACE_WITH_ROOT_PASSWORD", (New-RandomBase64))
$template = $template.Replace("REPLACE_WITH_SECURE_JWT_SECRET", (New-RandomBase64))
$template = $template.Replace(
    "DOCKER_COURIER_SWAGGER_ENABLED=false",
    "DOCKER_COURIER_SWAGGER_ENABLED=true"
)
Set-Content -Path .env -Value $template -Encoding ASCII
Remove-Variable template
git check-ignore .env
```

Expected: Git reports `.env` as ignored. If it does not, stop and fix the ignore configuration before staging any files.

This creates independent random database, root and JWT secrets without printing them. The private `.env` must be protected and excluded from Git. Back it up securely outside the repository. The generated database passwords use Base64 characters that are safe for the unquoted template values. If a custom password contains special characters, follow Compose environment-file quoting rules and verify a private configuration without printing resolved values.

The committed Compose environment contract is:

| Input in .env | Purpose / normal setting |
| --- | --- |
| DOCKER_COURIER_DB_USERNAME | `courier_app` |
| DOCKER_COURIER_DB_PASSWORD | Unique MySQL application-user password |
| DOCKER_MYSQL_ROOT_PASSWORD | Separate MySQL root password |
| DOCKER_COURIER_JWT_SECRET | Separate Base64 32-byte signing key |
| DOCKER_COURIER_ADMIN_BOOTSTRAP_ENABLED | `false` except approved first-admin provisioning |
| DOCKER_COURIER_ADMIN_EMAIL / DOCKER_COURIER_ADMIN_PASSWORD | Empty during normal operation |
| DOCKER_COURIER_PAYMENT_SIMULATION_ENABLED | `false` normally; enable only for local simulated testing when needed |
| DOCKER_COURIER_SWAGGER_ENABLED | `true` for a local demonstration, otherwise `false` |
| DOCKER_COURIER_AI_ENABLED | `false` ordinarily |
| DOCKER_COURIER_AI_MODEL | `qwen3:1.7b` |

Compose maps these inputs to the application's `COURIER_*` variables, uses `jdbc:mysql://mysql:3306/courier_logistics_docker_db`, and supplies the container-specific AI URL `http://ollama:11434`.

### 5.2 Start MySQL and the application

```powershell
docker compose --env-file .env config --quiet
docker compose --env-file .env up -d --build mysql app
docker compose ps
```

Wait for the MySQL health check and application startup. If needed, inspect only the relevant logs privately:

```powershell
docker compose logs --tail=80 mysql
docker compose logs --tail=80 app
Invoke-RestMethod "http://localhost:8081/actuator/health"
```

Expected: MySQL healthy, app running, health `UP`. Swagger: http://localhost:8081/swagger-ui/index.html when enabled.

### 5.3 Initialize the fresh Docker database once

After Hibernate creates the tables, on a fresh Docker database only, check whether the role constraint already exists. Enter the container's MySQL console interactively without printing a password:

```powershell
docker compose exec mysql sh -c 'export MYSQL_PWD=$MYSQL_PASSWORD; exec mysql --protocol=TCP -h 127.0.0.1 -u $MYSQL_USER $MYSQL_DATABASE'
```

At the MySQL prompt:

```sql
SELECT DATABASE();
SHOW TABLES;
SELECT CONSTRAINT_NAME, ENFORCED
FROM information_schema.TABLE_CONSTRAINTS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'user_accounts'
  AND CONSTRAINT_NAME = 'chk_user_account_role_association';
EXIT;
```

Expected database: `courier_logistics_docker_db`. If the constraint is absent and this is a fresh schema, apply the committed script once. If the constraint exists, inspect the lock row and do not rerun the ALTER statement.

```powershell
Get-Content .\docker\mysql\post-schema-init.sql -Raw |
    docker compose exec -T mysql sh -c 'export MYSQL_PWD=$MYSQL_PASSWORD; exec mysql --protocol=TCP -h 127.0.0.1 -u $MYSQL_USER $MYSQL_DATABASE'
```

Verify the lock and constraint using the same interactive MySQL console:

```sql
SELECT lock_name FROM security_locks
WHERE lock_name = 'ACCOUNT_MANAGEMENT';

SELECT CONSTRAINT_NAME, ENFORCED
FROM information_schema.TABLE_CONSTRAINTS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'user_accounts'
  AND CONSTRAINT_NAME = 'chk_user_account_role_association';

SELECT COUNT(*) AS total_accounts FROM user_accounts;
EXIT;
```

Then follow the Docker section of [ADMIN_ACCOUNT_SETUP.md](ADMIN_ACCOUNT_SETUP.md). Provision the first administrator only when the account table is empty. Use the private `.env`, recreate only the app, verify provisioning, immediately disable bootstrap and clear its temporary email/password, recreate again, and change the password via authenticated API. Never publish these credentials. For an existing, initialized volume, skip these steps.

### 5.4 Routine Docker startup and shutdown

For an existing installation with its original private `.env` and initialized database volume:

```powershell
docker compose --env-file .env config --quiet
docker compose --env-file .env up -d mysql app
docker compose ps
Invoke-RestMethod "http://localhost:8081/actuator/health"
```

If you changed Java source or the Dockerfile, rebuild intentionally with `docker compose --env-file .env up -d --build mysql app`. If you changed an app environment value, recreate the app:

```powershell
docker compose --env-file .env up -d --no-build --no-deps --force-recreate app
```

MySQL credentials are initialized when its data directory is first created. Changing the corresponding `.env` values does not automatically update users/passwords in an existing MySQL volume. Keep the matching original credentials or follow a reviewed database credential rotation procedure.

Stop the containers while retaining them and their data:

```powershell
docker compose stop
```

Alternatively, `docker compose down` removes containers and networks but normally retains named volumes. **Do not use `docker compose down -v`** unless you have explicitly decided to permanently remove the project's persisted data after a verified backup. Never prune unused volumes indiscriminately. The project declares the `mysql-data` and `ollama-data` named volumes under Compose project name `courier-logistics`.

## 6. Optional local Spring AI

The implemented assistant uses Spring AI 2.0.1 with Ollama and model `qwen3:1.7b`. It is not required for the business APIs and is disabled on Railway. AI responses are not guaranteed to be accurate; access remains subject to the application's authorization rules.

### 6.1 Native Windows Ollama demo (recommended on a laptop)

Install Ollama from its official download page, then run:

```powershell
ollama --version
ollama pull qwen3:1.7b
ollama list
Invoke-RestMethod "http://localhost:11434/api/tags"
```

If the local service is not reachable, start the Ollama desktop application or run `ollama serve` in a dedicated terminal. If already running, do not start a duplicate server. Model downloading is disabled in the Spring AI configuration, so pull the model first.

Stop the native Spring Boot app if already running. In the same correctly configured development PowerShell session:

```powershell
$env:COURIER_AI_ENABLED = "true"
$env:COURIER_AI_BASE_URL = "http://localhost:11434"
$env:COURIER_AI_MODEL = "qwen3:1.7b"
$env:COURIER_SWAGGER_ENABLED = "true"

.\mvnw.cmd spring-boot:run
```

Open Swagger, locate the AI assistant operation, and use the request schema shown by Swagger or the project's API guide. Login privately with an authorized account, supply its Bearer token, and ask a question about a known synthetic shipment that the account is permitted to access. Use a normal non-AI endpoint to verify the returned shipment facts.

The committed defaults include a rate limit of five requests, one concurrent AI request, 5-second HTTP connection timeout, 120-second read timeout, and a maximum of one attempt (no repeated retries). Avoid sending repeated expensive requests. A first inference can be slower while the model loads.

When finished, stop the app, set `COURIER_AI_ENABLED=false`, and restart normally if needed. You may unload the model with `ollama stop qwen3:1.7b`.

### 6.2 Compose-based AI (alternative)

Do not run native Ollama and the Compose AI stack at the same time on a low-memory machine. With the existing initialized Docker database and private `.env`, keep `DOCKER_COURIER_AI_ENABLED=false` initially and start/pull the model into the internal Ollama service:

```powershell
docker compose --env-file .env --profile ai up -d ollama
docker compose --env-file .env --profile ai exec ollama ollama pull qwen3:1.7b
docker compose --env-file .env --profile ai exec ollama ollama list
```

Edit the private `.env`: set `DOCKER_COURIER_AI_ENABLED=true`, `DOCKER_COURIER_AI_MODEL=qwen3:1.7b`, and enable Swagger if needed. Start the core services:

```powershell
docker compose --env-file .env --profile ai up -d mysql ollama
docker compose --env-file .env --profile ai up -d --no-build --no-deps --force-recreate app
docker compose --env-file .env --profile ai ps
Invoke-RestMethod "http://localhost:8081/actuator/health"
```

Use the same authorized AI demonstration procedure described above, with base URL http://localhost:8081. The app reaches the model at `http://ollama:11434` over the Compose network, not at the app container's localhost. The Compose file does not publish the Ollama port or specify GPU access, so Docker inference may be slower than native Ollama on supported GPU hardware.

After the demo, edit `.env` to set `DOCKER_COURIER_AI_ENABLED=false`, recreate the app using the command in Section 5.4, and stop Ollama:

```powershell
docker compose --env-file .env --profile ai stop ollama
```

The downloaded model remains in the named volume. Do not delete its volume for normal shutdown.

## 7. Isolated automated testing

The reported verified baseline is **213 tests across 19 suites, zero failures, errors or skipped tests**. Native MySQL is required by the integration test profile, which explicitly targets localhost:3306 and user `courier_test`. The unexposed Docker MySQL service is not the native test database.

### 7.1 Fresh test database

Only when setting up the isolated test database for the first time, connect as a local MySQL administrator and create the schema and restricted account:

```sql
CREATE DATABASE IF NOT EXISTS courier_logistics_test_db
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'courier_test'@'localhost'
    IDENTIFIED BY '<unique isolated test database password>';

GRANT ALL PRIVILEGES ON courier_logistics_test_db.*
    TO 'courier_test'@'localhost';

SHOW GRANTS FOR 'courier_test'@'localhost';
```

Use a distinct test JWT key and password. Test profile configuration disables administrator bootstrap and AI; it also sets its own issuer/audience, connection pool and rate limits for regression testing.

Use a **new, dedicated PowerShell window** to define the private-input helper in Section 3.2 and configure only test credentials. The native datasource inputs are also deliberately pointed at the test schema as a safety guard for any application context that uses the base configuration:

```powershell
Set-Location "D:\My Project\courier-logistics-tracking-system"

$env:COURIER_TEST_DB_PASSWORD = Read-PrivateText "Test database password"
$env:COURIER_TEST_JWT_SECRET = Read-PrivateText "Test JWT signing secret"

$env:COURIER_DB_URL = "jdbc:mysql://localhost:3306/courier_logistics_test_db"
$env:COURIER_DB_USERNAME = "courier_test"
$env:COURIER_DB_PASSWORD = $env:COURIER_TEST_DB_PASSWORD
$env:COURIER_JWT_SECRET = $env:COURIER_TEST_JWT_SECRET

$env:COURIER_ADMIN_BOOTSTRAP_ENABLED = "false"
$env:COURIER_AI_ENABLED = "false"
$env:COURIER_PAYMENT_SIMULATION_ENABLED = "false"
$env:COURIER_SWAGGER_ENABLED = "false"
```

For a truly fresh test schema, with no other native app using port 8080, temporarily start the application in that dedicated session to let Hibernate create the test tables:

```powershell
.\mvnw.cmd spring-boot:run
```

Once startup completes, stop it with Ctrl+C. Do not log in or bootstrap an administrator against the test database. In Workbench, select `courier_logistics_test_db` and verify the tables and existing role constraint. If the role constraint is absent, open `docker/mysql/post-schema-init.sql` in an unsaved copy, replace only its first `USE` line with `USE courier_logistics_test_db;`, and run the script on that isolated schema. Verify the `ACCOUNT_MANAGEMENT` row and enforced role association constraint as in Section 4.3 using the test database. Do not run the duplicate ALTER on a previously initialized database.

### 7.2 Run regression tests

With the isolated database available and its test credentials configured in the dedicated shell:

```powershell
.\mvnw.cmd clean test
```

Use the project's existing JUnit/Mockito test suite; do not execute standalone HTTP concurrency programs against development IDs.

Check the Maven summary and Surefire reports:

```powershell
Get-ChildItem .\target\surefire-reports -Filter "*.txt"
```

The test suite should show no failures or errors, and the latest previously reported total is 213 tests. If results differ after later code changes, report the new actual total rather than claiming the old baseline. Do not rerun against production to diagnose a local failure. Close the dedicated test shell after completion so its test-only datasource variables cannot affect ordinary development startup.

## 8. Basic verification and practical startup checklist

After native or Docker startup, use the matching base URL in your private Postman environment:

- Native: `http://localhost:8080`
- Docker: `http://localhost:8081`
- Hosted demo: use the HTTPS links in the README. Do not use hosted administrative credentials for a public demo.

A minimal health/security check (not a replacement for the full test suite):

| Request | Expected purpose/result |
| --- | --- |
| `GET /actuator/health` | HTTP 200, status UP once started |
| Swagger UI / `GET /v3/api-docs` | API documentation when enabled |
| `POST /api/auth/login` | HTTP 200 for a valid private account |
| `GET /api/auth/me` with valid Bearer token | Current account and role; mandatory password state |
| Protected business request without token | HTTP 401 |
| Protected request with insufficient role | HTTP 403; private resource ownership checks may return 404 |
| Public shipment tracking | Deliberately limited status and timeline for a known synthetic tracking ID |

JWTs expire after 900 seconds. Reauthenticate when needed; there is no refresh-token workflow. Do not put real credentials or tokens in exported Postman environments. For a complete workflow including shipment booking, tracking, payment, warehouse and agent state, follow the interview demo guide and use synthetic records only.

## 9. Back up and recover after formatting

### 9.1 Before reinstalling Windows

Back up these items securely **outside the computer or disk being formatted**:

- Uncommitted project files (review `git status --short`); ensure approved source changes and documentation are saved in the repository before formatting.
- A verified MySQL development data export if existing shipments/accounts need to be preserved. Test data is ordinarily reproducible and does not need to be retained.
- Docker database export if its synthetic records/accounts must survive a Docker Desktop uninstall or OS format. A named volume is persistent across ordinary restarts, not necessarily across a disk format.
- Matching native database account/password, development and test JWT keys, private Docker `.env`, and any credentials needed for the intended environment, stored securely.
- Sanitized Postman collection/environment exports, project documentation and any approved demonstration media.
- Necessary GitHub account recovery information and private keys only in a secure backup. Alternatively create a new SSH key after reinstalling and revoke an old unused key. Keep cloud secrets inside authorized deployment configuration, never in a public backup.

Before exporting data, stop the application or perform the export during a controlled idle period. Database dumps can contain personal data, password hashes and business records. Treat them as confidential; never commit them to Git.

### 9.2 Native database backup

Using MySQL Workbench **Server → Data Export**, select only `courier_logistics_db`, export structure and data to a self-contained SQL file at the chosen protected backup location, and verify the export. Do not export all unrelated MySQL databases.

Alternatively, if `mysqldump` is on PATH, use the following example with local authorized database credentials (password is entered interactively, not on the command line). Create the chosen external backup directory first and replace the path:

```powershell
mysqldump -h localhost -P 3306 -u courier_dev -p --single-transaction --no-tablespaces --databases courier_logistics_db --result-file="E:\PrivateBackups\courier_logistics_db.sql"
```

Confirm exit status success, inspect the size locally and store the dump securely. Do not post the dump in chat.

### 9.3 Docker database backup (without publishing MySQL port)

With the existing Docker MySQL service running, stop the app first. Choose a protected directory outside the repository and ensure that the destination does not overwrite a previous backup.

```powershell
docker compose stop app

docker compose exec -T mysql sh -c 'export MYSQL_PWD=$MYSQL_PASSWORD; exec mysqldump --protocol=TCP -h 127.0.0.1 -u "$MYSQL_USER" --single-transaction --no-tablespaces --databases "$MYSQL_DATABASE" > /tmp/courier-logistics-backup.sql'
```

Confirm the dump command succeeds, then copy it directly to the private destination:

```powershell
docker compose cp mysql:/tmp/courier-logistics-backup.sql "E:\PrivateBackups\courier_logistics_docker_db.sql"
Get-Item "E:\PrivateBackups\courier_logistics_docker_db.sql"
```

Once the copied backup is verified and securely retained, remove the temporary dump from the container:

```powershell
docker compose exec -T mysql rm -f /tmp/courier-logistics-backup.sql
```

Restart the app using Section 5.4 as needed. This is a proposed backup procedure consistent with the Compose configuration; validate restore independently before relying on any backup.

### 9.4 Restoration sequence on a fresh laptop

1. Install the required software in Section 2, then clone the repository as in Section 3.
2. Recover private credentials from secure storage. Do not use an original cloud secret for the local application.
3. If restoring native data, create the correct schema/user with appropriate privileges. With the app stopped, use Workbench **Server → Data Import** to restore the self-contained dump into the intended empty development schema. Check the selected target; never import over a working database without an explicit backup and plan. Verify structure, the role constraint, lock row and expected account/shipment counts.
4. If restoring a Docker dump, prepare the matching private `.env` and start **only MySQL** using `docker compose --env-file .env up -d mysql`. Wait until healthy. Restore the backup into the correct empty Docker database, not an existing initialized database. If importing the example dump from Section 9.3, copy it into the container and import it via the application database user:

```powershell
docker compose cp "E:\PrivateBackups\courier_logistics_docker_db.sql" mysql:/tmp/courier-logistics-restore.sql
docker compose exec -T mysql sh -c 'export MYSQL_PWD=$MYSQL_PASSWORD; exec mysql --protocol=TCP -h 127.0.0.1 -u "$MYSQL_USER" "$MYSQL_DATABASE" < /tmp/courier-logistics-restore.sql'
```

   Confirm success; check database/table counts, lock row and role constraint using the private MySQL console from Section 5.3. Confirm the copy and then remove the temporary restore file using `docker compose exec -T mysql rm -f /tmp/courier-logistics-restore.sql`. Start the app normally with bootstrap disabled.

5. If the database was restored with its existing accounts and constraints, do **not** run fresh schema initialization or first-admin bootstrap. Use existing account credentials; old JWTs may need reauthentication even when the key was preserved.
6. If no valid backup exists, initialize a fresh schema using Sections 4.3 or 5.3 and bootstrap a new local administrator. Old shipment data and accounts cannot be recovered from Git alone.
7. Create or restore the isolated test schema separately. Re-download the optional Ollama model when needed.
8. Verify application health, private login, a synthetic tracking example, and the regression suite. Use the full interview demonstration guide for a rehearsal.

## 10. Troubleshooting

| Symptom | First action |
| --- | --- |
| Maven uses the wrong Java version | Check `java -version`, `javac -version`, `JAVA_HOME` and `.\mvnw.cmd -version`; reopen PowerShell after fixing PATH. |
| MySQL connection refused | Verify the intended database service, host, port and local listening status. |
| MySQL access denied | Check the exact database user, schema, environment and matching private password. Do not switch to root as a permanent app fix. |
| Missing configuration placeholder or JWT key error | Set the required `COURIER_*` or `DOCKER_COURIER_*` inputs for the selected mode; check the private key is valid Base64 for 32 bytes. Do not log its value. |
| Port 8080/8081 already in use | Identify the existing process with `Get-NetTCPConnection -LocalPort 8080,8081 -State Listen -ErrorAction SilentlyContinue`; stop only the intended existing app/container, not unrelated services. |
| Boot succeeds but account bootstrap/management fails | Verify the correct schema, `ACCOUNT_MANAGEMENT` row and enforced `chk_user_account_role_association`; do not rerun ALTER blindly. |
| Swagger UI is unavailable | Check the intended mode's Swagger enablement flag and correct base URL; recreate/restart the app after configuration changes. |
| 401 Unauthorized | Login again, use the new Bearer token, and check that the selected token belongs to the same environment and account. |
| 403 Forbidden | Check account role and mandatory password change state. Do not weaken Spring Security to make a request work. |
| Docker engine unavailable | Start Docker Desktop, verify WSL status, then run `docker version`. |
| Docker MySQL initialization is slow | Wait for the health check and inspect private logs; do not delete the volume. |
| Existing Docker DB stops accepting new .env passwords | Recover the matching original credentials or perform reviewed database password rotation. MySQL does not reinitialize an existing data directory. |
| AI model unavailable | Confirm Ollama is running, the configured URL is correct for the mode, and the exact model was pulled. Disable AI if not needed. |
| AI requests slow or memory limited | Use one request at a time and the existing small model; close unnecessary applications. Stop Ollama after the demo. |
| Test ApplicationContext failure | Inspect the first full error, ensure isolated test datasource and JWT variables exist, and verify required schema initialization. Do not test against development or cloud data. |
| Hosted demo returns HTTP 502 on first request | Use the documented HTTPS health endpoint, allow time for Railway's cold start and retry. A hosted trial has no guaranteed uptime; local operation remains available. |

## 11. Shutdown and safe handoff

- Native app: Ctrl+C in its terminal or stop only the corresponding Eclipse launch.
- Docker: `docker compose stop` for normal shutdown and data retention; if enabled, stop the optional Ollama service as well.
- Native Ollama: unload the model or close the service when not needed.
- For a finished PowerShell session, close it or remove its application-specific private environment variables. Do not clear unrelated machine configuration.
- Review Git status before any authorized commit. Never stage or push secret-bearing files.
- Prefer local synthetic demo data and the read-only public hosted tracking link when showing the project to a recruiter.

Keep this runbook with the project. The recovery process is successful when the correct environment starts, the health endpoint responds, authorized login works, initialized security constraints remain intact, persisted data is available if restored, and the required tests pass in the separate test database.
