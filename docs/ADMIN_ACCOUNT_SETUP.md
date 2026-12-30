# Courier and Logistics Tracking System — Administrator Setup & Account Management

## Purpose

This guide documents first-time administrator bootstrap, secure local configuration, normal login, password changes, and administrator account creation/reset. It applies to the existing Java 25 / Spring Boot 4.1.2 backend with JWT authentication, MySQL and PowerShell, whether run natively, through Docker Compose or on Railway. The project implements 82 APIs, and the latest reported local regression run passed 213 tests across 19 suites. This document focuses on account management, not the entire regression suite. Examples use placeholders; do not store actual credentials or JWTs in documentation, source control, shared collections or screenshots.

## Environment selection

| Environment | Database | Application base URL | Bootstrap policy |
| --- | --- | --- | --- |
| Native development | `courier_logistics_db` | `http://localhost:8080` | First-time setup only |
| Docker Compose | `courier_logistics_docker_db` | `http://localhost:8081` | First-time setup only; use private `.env` |
| Automated tests | `courier_logistics_test_db` | Isolated test context | Disabled |
| Railway cloud | `courier_logistics_cloud_db` | HTTPS deployment URL in the README | Already provisioned; keep disabled |

Use the correct database, account and signing key for each environment. Credentials are never interchangeable. Follow the environment's schema initialization and account-management security lock prerequisites before starting bootstrap.

## 1. Native development pre-check

Start MySQL and verify the development database. The test database must not be used for development bootstrap. For a fresh development schema, start the application with bootstrap disabled first so Hibernate can create the tables, then apply the required account-role constraint and ACCOUNT_MANAGEMENT lock initialization for the development schema. The Docker SQL script targets the Docker database by name: do not run it unchanged against development or cloud.

```sql
SELECT COUNT(*) AS total_accounts
FROM courier_logistics_db.user_accounts;
```

The initial bootstrap is intended only for first-time setup. If an administrator already exists, use normal login or authenticated account management instead; changing the bootstrap password does not reset an existing account.

## 2. First-time administrator bootstrap (Windows PowerShell)

Open PowerShell in the project root:

```powershell
cd "D:\My Project\courier-logistics-tracking-system"
```

The current session must have the development datasource credentials and development JWT secret configured. Do not display their values.

Set the bootstrap variables for this PowerShell session only:

```powershell
$env:COURIER_ADMIN_BOOTSTRAP_ENABLED = "true"
$env:COURIER_ADMIN_EMAIL = Read-Host "Enter administrator email"

$password = Read-Host "Enter temporary administrator password" -AsSecureString
$pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($password)

try {
    $env:COURIER_ADMIN_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
}
finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
}

Remove-Variable password
```

Choose a unique temporary password containing at least 15 characters and no more than 72 UTF-8 bytes. Do not reuse a personal password. The environment variable remains in the current process until it is cleared, even after removing the temporary variable.

Run in the same PowerShell session:

```powershell
.\mvnw.cmd spring-boot:run
```

Expected application log: `Initial administrator account created successfully` for a newly provisioned administrator. Existing accounts are not reset by repeating bootstrap.

If the password is rejected, stop the failed run if necessary, repeat the secure password prompt and assignment above using a valid temporary password, and restart. A Maven BUILD SUCCESS line alone does not prove the application started; check the application log and SQL result.

## 3. Verify the administrator

In MySQL Workbench:

```sql
SELECT id, role, active, password_change_required, token_version
FROM courier_logistics_db.user_accounts;
```

For the newly created first administrator, expect ADMIN, active = 1, password_change_required = 1, token_version = 0. Treat any account list as private operational information.

Do not select or share password_hash.

## 4. Disable bootstrap after successful creation

Stop the application with Ctrl+C in the same PowerShell session, then execute:

```powershell
$env:COURIER_ADMIN_BOOTSTRAP_ENABLED = "false"
Remove-Item Env:COURIER_ADMIN_PASSWORD -ErrorAction SilentlyContinue
Remove-Item Env:COURIER_ADMIN_EMAIL -ErrorAction SilentlyContinue

.\mvnw.cmd spring-boot:run
```

The existing administrator remains in the database. Leave bootstrap disabled during normal operation. The development app runs at http://localhost:8080 by default; production deployments must use HTTPS and a protected secret store.

## 5. Log in using Postman

Use POST `{{baseUrl}}/api/auth/login`. For native development set baseUrl to `http://localhost:8080`; for Docker use `http://localhost:8081`. Use the HTTPS deployment URL only for an authorized, private cloud administration session. Set Authorization to No Auth; Body: raw JSON.

```json
{
  "email": "<administrator email>",
  "password": "<temporary administrator password>"
}
```

Expected: HTTP 200, access token in data.accessToken, tokenType Bearer, expiresIn 900 seconds. Copy the token privately into the Postman environment as a local/sensitive value (or Vault). Do not share the response or token.

GET `{{baseUrl}}/api/auth/me` with Authorization: Bearer Token. Expect ADMIN and passwordChangeRequired = true. Business operations and account administration must return HTTP 403 until the password is changed.

## 6. Change the initial password

PATCH `{{baseUrl}}/api/auth/change-password`

Authorization: Bearer Token (current token); Body: raw JSON.

```json
{
  "currentPassword": "<temporary administrator password>",
  "newPassword": "<new unique password>",
  "confirmPassword": "<same new unique password>"
}
```

Expected: HTTP 200. The current and previously issued access tokens are revoked. Login again using the new password and replace the saved access token. GET /api/auth/me should now show passwordChangeRequired = false.

SQL verification (no credential values):

```sql
SELECT id, role, active, password_change_required, token_version
FROM courier_logistics_db.user_accounts;
```

Expect password_change_required = 0; token_version has increased.

## 7. Create another administrator or business account

Only an active administrator who has changed their initial password may provision accounts.

POST `{{baseUrl}}/api/accounts` with the ready administrator's Bearer token and raw JSON.

```json
{
  "email": "<new account email>",
  "password": "<temporary unique password>",
  "confirmPassword": "<same temporary unique password>",
  "role": "ADMIN",
  "customerId": null,
  "deliveryAgentId": null
}
```

Expected: HTTP 201. ADMIN and OPERATIONS_MANAGER require no business profile. For CUSTOMER use an existing active customerId and null deliveryAgentId. For DELIVERY_AGENT use an existing active deliveryAgentId and null customerId. Each linked profile can have only one account. The new account must log in and change its temporary password before business use.

GET `{{baseUrl}}/api/accounts` with the administrator token lists accounts.

## 8. Reset another account's password

Use PATCH `{{baseUrl}}/api/accounts/{id}/reset-password` with an authorized administrator's Bearer token.

```json
{
  "newPassword": "<temporary reset password>",
  "confirmPassword": "<same temporary reset password>"
}
```

Expected: HTTP 200, existing tokens revoked and mandatory password change enabled. Resetting a disabled account does not reactivate it. The affected user must log in with the reset password, then use the change-password API and log in again.

Normal password change and an administrator-authorized reset are the supported workflows. If every administrator has lost access, do not attempt to change hashes manually or use bootstrap as a password reset; follow a reviewed recovery procedure for the deployment.

## 9. Docker Compose first-time administrator setup

For an **existing, initialized** Docker volume, do not run bootstrap or repeat schema initialization. Start the services and log in normally.

For a **fresh** local Docker database:

1. From the repository root, prepare the private `.env` from `.env.example` if it does not already exist. Set unique database credentials and a separate random Base64 32-byte JWT key using the documented Compose inputs. Keep `DOCKER_COURIER_ADMIN_BOOTSTRAP_ENABLED=false` initially. Keep payment simulation and AI disabled unless specifically needed.
2. Validate without printing the expanded Compose configuration, then start MySQL and the app:

   ```powershell
   docker compose --env-file .env config --quiet
   docker compose --env-file .env up -d --build mysql app
   docker compose ps
   ```

3. Verify `http://localhost:8081/actuator/health` and confirm Hibernate created the schema. Apply the existing security initialization script once for this fresh Docker database:

   ```powershell
   Get-Content .\docker\mysql\post-schema-init.sql -Raw |
       docker compose exec -T mysql sh -c 'export MYSQL_PWD=$MYSQL_PASSWORD; exec mysql --protocol=TCP -h 127.0.0.1 -u $MYSQL_USER $MYSQL_DATABASE'
   ```

   The SQL script targets `courier_logistics_docker_db`. Do not rerun constraint creation on an already initialized schema. If initialization fails or only partially succeeds, inspect and correct the schema instead of blindly rerunning it.

4. Edit the private `.env` using the exact bootstrap inputs in `.env.example`: set `DOCKER_COURIER_ADMIN_BOOTSTRAP_ENABLED=true`, the intended unique administrator email and temporary password. Do not put these values into shell history, Git or screenshots.

5. Recreate only the application container:

   ```powershell
   docker compose --env-file .env up -d --no-build --no-deps --force-recreate app
   docker compose ps
   ```

6. Confirm successful bootstrap in the app logs or by an authorized database check. Immediately set the bootstrap flag back to `false`, clear both temporary bootstrap credential inputs in the private `.env`, and recreate the app again with the same command.

7. Set Postman baseUrl to `http://localhost:8081`. Complete Sections 5–6: login, change the temporary password, reauthenticate and verify that mandatory password change is false.

Do not delete the Docker volume as part of account setup. Normal restart retains the existing accounts.

## 10. Railway cloud administration

Cloud administrator provisioning, password change and account administration were verified on 30 December 2026. The existing cloud administrator has already been provisioned; bootstrap is disabled and the temporary bootstrap secrets were cleared. **Do not repeat that bootstrap or a previous emergency recovery.**

- Administer the service through authorized HTTPS requests, keeping real credentials and tokens private.
- Keep MySQL on the private service network. Store deployment credentials in Railway secret/configuration variables, not in Git or the public README.
- For a future authorized new cloud environment, initialize its own schema and security lock before any first-admin bootstrap, use separate secrets, provision the first admin privately, disable bootstrap and clear temporary inputs immediately, then rotate the password through the normal API.
- Use normal password changes or an administrator-authorized reset. If all administrators have lost access, stop and plan a separately reviewed account recovery with backup and verification rather than changing hashes manually.
- Never share a live administrative account with recruiters. Use the public synthetic tracking route, Swagger contract and a private local demo instead.

## 11. Logout and security handling

POST `{{baseUrl}}/api/auth/logout` with a Bearer token revokes previously issued tokens for the account. Login again before accessing protected endpoints.

Never commit actual passwords, tokens, bootstrap secrets, database credentials or JWT signing keys. Keep secrets outside tracked files. Do not publish test or development credentials in the README. Export Postman collections/environments with placeholders only. See the [security guide](../SECURITY.md) for authentication, role authorization and production-hardening notes.
