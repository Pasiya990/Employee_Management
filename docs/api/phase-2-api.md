# Phase 2 API

All routes use `/api/v1`. Except health, CSRF bootstrap, login, forgot-password, and reset-password, routes require an authenticated session. Unsafe requests require the CSRF token from `GET /auth/csrf` in `X-XSRF-TOKEN`. Use `credentials: include` from the configured CORS origin.

Authentication failures return a generic 401; request rate limits return 429 with the same generic credential text. Permission failures return 403. Bean validation returns 400; missing resources 404; conflicts/business rules 409.

## Authentication

| Method / path | Permission | Behavior |
|---|---|---|
| GET `/auth/csrf` | Public | Issues CSRF cookie and returns `{ "token": "..." }`. |
| POST `/auth/login` | Public + CSRF | Body: `{ "email":"employee@example.org", "password":"..." }`; creates a rotating server session and returns safe `/me` profile. |
| POST `/auth/logout` | Authenticated + CSRF | Invalidates session; 204. |
| GET `/auth/me` | Authenticated | Safe employee profile, active roles, current department and permissions. |
| POST `/auth/change-password` | Authenticated + CSRF | `{ "currentPassword":"...", "newPassword":"at least twelve characters" }`; invalidates active sessions; 204. |
| POST `/auth/forgot-password` | Public + CSRF | `{ "email":"employee@example.org" }`; generic 202 response whether or not eligible. Delivery requires configured SMTP. |
| POST `/auth/reset-password` | Public + CSRF | `{ "token":"one-time-token", "newPassword":"at least twelve characters" }`; 204 on success, token single-use. |

## User accounts

All operations require `SYSTEM_ADMIN` plus the named permission.

| Method / path | Additional authority | Body / result |
|---|---|---|
| GET `/user-accounts?page=0&size=20` | USER_ACCOUNT_VIEW | Paged safe account views. |
| GET `/user-accounts/{id}` | USER_ACCOUNT_VIEW | Safe account view. |
| POST `/user-accounts` | USER_ACCOUNT_CREATE | `{ "employeeId":1,"email":"employee@example.org","initialPassword":"at least twelve characters" }`; creates the active account and returns no password (201). |
| PATCH `/user-accounts/{id}/status` | USER_ACCOUNT_DISABLE | `{ "status":"DISABLED" }`; revokes sessions. |
| POST `/user-accounts/{id}/reset-password` | USER_ACCOUNT_RESET_PASSWORD | Sends reset mail if configured; generic 202. |

## Roles and permissions

| Method / path | Authority | Behavior |
|---|---|---|
| GET `/roles`, GET `/roles/{id}` | ROLE_VIEW | List or read role metadata. |
| POST `/roles` | ROLE_CREATE | `{ "name":"Analyst","code":"ANALYST","description":"..." }`; custom role (201). |
| PUT `/roles/{id}` | ROLE_UPDATE | Replace role metadata; protected system-role identity cannot change. |
| GET `/permissions` | PERMISSION_VIEW | Read seeded permission catalog. |
| GET `/roles/{id}/permissions` | ROLE_VIEW | Read assigned permissions. |
| PUT `/roles/{id}/permissions` | PERMISSION_MANAGE + SYSTEM_ADMIN | `{ "permissionIds":[1,2] }`; replaces mapping subject to protected-role rules. |
| GET `/employees/{id}/roles` | ROLE_VIEW | Role assignment history. |
| POST `/employees/{id}/roles` | ROLE_ASSIGN + SYSTEM_ADMIN | `{ "roleId":3,"departmentId":2,"startDate":"2026-12-17" }`; Department Head requires its current department (201). |
| DELETE `/employees/{id}/roles/{assignmentId}` | ROLE_REVOKE + SYSTEM_ADMIN | Soft-revokes assignment; historical row remains. |

The system administrator cannot assign roles to themselves or revoke/disable the last active SYSTEM_ADMIN. Department-specific roles cease granting access if the employee's current membership no longer matches. No project/task endpoints are included in Phase 2.

## Security audit

| Method / path | Permission | Behavior |
|---|---|---|
| GET `/security/audit-events?page=0&size=50` | AUDIT_VIEW | Returns newest security events first; page size is limited to 200. |
