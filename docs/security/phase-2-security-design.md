# Phase 2 security design

## Architecture

Authentication uses existing `employees` records and a one-to-one `user_accounts` row. Login resolves the account by case-insensitive email, verifies a BCrypt hash (work factor 12), and stores the authenticated principal in an HttpOnly server session. The configured session idle timeout is 30 minutes; session IDs rotate at login and reset/change-password operations expire registered sessions. The session registry is in-memory, so this deployment is single-instance. A shared/distributed Spring Session store is required before horizontal scaling.

Passwords are never stored or returned in clear text. Policy requires 12 characters, rejects a small local common-password list, and caps UTF-8 input at BCrypt's 72-byte safe limit. Reset tokens are 256-bit random values, delivered only by email, stored as SHA-256 hashes, expire after 30 minutes, are single-use under a row lock, and are limited to three requests per account per hour. Password reset is inactive by default until mail is enabled and configured.

There is no public registration. Account creation is authorized by `USER_ACCOUNT_CREATE` plus `SYSTEM_ADMIN`; the authorized caller supplies an initial password which is hashed and never returned. It must be delivered to the employee through a secure out-of-band channel. Account login email must match the employee email, and employee email updates synchronize to the account in the same transaction.

## Browser sessions, CSRF and CORS

All non-public API endpoints require authentication. `GET /api/v1/auth/csrf` returns a CSRF token and sets the `XSRF-TOKEN` cookie; send the token in `X-XSRF-TOKEN` for unsafe requests, including login and logout. CSRF stays enabled. The `JSESSIONID` cookie is HttpOnly, SameSite=Lax by default, and Secure according to `SESSION_COOKIE_SECURE`. The `prod` profile forces Secure and defaults SameSite to None; use HTTPS and set `APP_CORS_ALLOWED_ORIGINS` to exact trusted origins, comma-separated. Credentialed CORS never accepts `*`.

## Roles and permissions

Role assignments and role-permission rows are the source of truth. Authorities are permission codes; role names are included for protected technical routes. `SYSTEM_ADMIN` is technical administration only and has no default employee, department, performance, report, or audit data permissions. Role assignment, permission changes, and account administration endpoints additionally require `SYSTEM_ADMIN`.

| Role | Seeded access |
|---|---|
| CHAIRMAN | Organization-wide read access to departments, employees, projects, tasks, documents, performance summaries and organization reports; audit viewing. |
| GENERAL_MANAGER | Organization-wide operational access across the seeded business modules; no technical account/role administration. |
| DEPARTMENT_HEAD | Department view/manage, scoped employee operations, and the seeded project/task/document/performance/report permissions. |
| EMPLOYEE | Employee self-view and the future task/document/personal-performance permission catalog. |
| SYSTEM_ADMIN | User account and role/permission administration only. |

The catalog includes all Phase 2 permissions plus future project/task/document/performance/report codes. Future endpoints must enforce permission codes and data scope in their services; seeded codes do not implement Phase 3 features. System-role codes and identity cannot be changed. Core system-admin permissions cannot be removed, and technical security permissions cannot be assigned to Chairman/General Manager or ordinary custom roles.

## Department and employee scope

Chairman and General Manager are organization-wide business roles. A Department Head assignment must carry a department and that department must match the employee's current membership. Active assignments and permissions are reloaded on each authenticated API request, so a department transfer or role revocation takes effect on the next request. Stale department-specific assignments remain historical, but stop granting access when the user is no longer a current member of that department.

Employee APIs enforce `EMPLOYEE_VIEW` plus self, current Department Head scope, or organization-wide scope. Query filters from the client are intersected with server scope. `SYSTEM_ADMIN` does not bypass employee profile checks. Technical user-account and role APIs are separately permission protected.

## Account lifecycle and bootstrap

`ACTIVE`, `DISABLED`, `LOCKED`, and `PENDING_ACTIVATION` are supported. Only active accounts for active employees can authenticate. Failed login attempts are keyed by a one-way hash of normalized email and remote address, rate limited after five failures in 15 minutes, and pruned after two days. Login errors use a generic response. Do not configure untrusted proxy headers as client IP sources.

On a fresh deployment, provide `APP_BOOTSTRAP_ADMIN_EMAIL` and `APP_BOOTSTRAP_ADMIN_PASSWORD` as deployment secrets. The email must identify an existing active employee and match their employee email. If there is no active SYSTEM_ADMIN assignment, startup creates or uses that employee's account and assigns SYSTEM_ADMIN. No built-in credentials are provided. Remove these variables after bootstrap; later starts do not reset an existing administrator password.

Enable password reset by setting `APP_MAIL_ENABLED=true` and configuring `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `APP_MAIL_FROM`, and `APP_FRONTEND_BASE_URL`. The frontend must read the reset token from the URL fragment and POST it to the reset API. When mail is disabled or unavailable, forgot-password still returns the same generic response and does not disclose account existence.

Sensitive events (login success/failure, logout, password changes/resets, account changes, role changes/assignments, bootstrap) are stored in `security_audit_events`. Failure-login details contain only a hashed email key. Passwords, password hashes, reset tokens and session IDs are never written to audit details.

## Verification limits

The local MySQL database validated migrations through V14 and Hibernate schema validation. Automated tests cover password policy, principal department scope, role self-assignment/last-admin guards, Phase 1 health, and membership rules. Full browser session, password-reset delivery, and database rollback integration tests still need a dedicated MySQL Testcontainers environment; Docker was unavailable locally. Configure SMTP, HTTPS, exact CORS origins, and a shared session store before production or multi-instance use.
