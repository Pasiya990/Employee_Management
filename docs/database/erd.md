# Phase 1–4 entity relationship diagram

```mermaid
erDiagram
 ORGANIZATIONS ||--o{ DEPARTMENTS : contains
 EMPLOYEES ||--o{ EMPLOYEE_DEPARTMENT_MEMBERSHIPS : has
 DEPARTMENTS ||--o{ EMPLOYEE_DEPARTMENT_MEMBERSHIPS : records
 EMPLOYEES ||--o| USER_ACCOUNTS : authenticates
 EMPLOYEES ||--o{ EMPLOYEE_ROLE_ASSIGNMENTS : receives
 SYSTEM_ROLES ||--o{ EMPLOYEE_ROLE_ASSIGNMENTS : assigned
 DEPARTMENTS o|--o{ EMPLOYEE_ROLE_ASSIGNMENTS : scopes
 EMPLOYEES o|--o{ EMPLOYEE_ROLE_ASSIGNMENTS : assigns
 SYSTEM_ROLES ||--o{ ROLE_PERMISSIONS : grants
 PERMISSIONS ||--o{ ROLE_PERMISSIONS : catalog
 USER_ACCOUNTS ||--o{ PASSWORD_RESET_TOKENS : resets
 USER_ACCOUNTS o|--o{ SECURITY_AUDIT_EVENTS : actor
 USER_ACCOUNTS o|--o{ SECURITY_AUDIT_EVENTS : subject
 EMPLOYEES o|--o{ SECURITY_AUDIT_EVENTS : subject
 DEPARTMENTS ||--o{ PROJECTS : owns
 PROJECTS ||--o{ PROJECT_DEPARTMENTS : adds
 DEPARTMENTS ||--o{ PROJECT_DEPARTMENTS : participates
 ORGANIZATIONS { BIGINT id PK VARCHAR name VARCHAR code }
 DEPARTMENTS { BIGINT id PK BIGINT organization_id FK VARCHAR name VARCHAR code }
 EMPLOYEES { BIGINT id PK VARCHAR employee_number VARCHAR email VARCHAR employment_status }
 EMPLOYEE_DEPARTMENT_MEMBERSHIPS { BIGINT id PK BIGINT employee_id FK BIGINT department_id FK DATE start_date DATE end_date BOOLEAN is_primary VARCHAR transfer_reason }
 USER_ACCOUNTS { BIGINT id PK BIGINT employee_id FK VARCHAR email VARCHAR password_hash VARCHAR account_status }
 SYSTEM_ROLES { BIGINT id PK VARCHAR name VARCHAR code BOOLEAN is_system_role BOOLEAN is_active }
 PERMISSIONS { BIGINT id PK VARCHAR code VARCHAR module }
 ROLE_PERMISSIONS { BIGINT id PK BIGINT role_id FK BIGINT permission_id FK }
 EMPLOYEE_ROLE_ASSIGNMENTS { BIGINT id PK BIGINT employee_id FK BIGINT role_id FK BIGINT department_id FK BIGINT assigned_by FK DATE start_date DATE end_date DATETIME revoked_at }
 PASSWORD_RESET_TOKENS { BIGINT id PK BIGINT user_account_id FK CHAR token_hash DATETIME expires_at DATETIME used_at }
 LOGIN_ATTEMPTS { BIGINT id PK CHAR email_key INT failed_attempts DATETIME locked_until }
 SECURITY_AUDIT_EVENTS { BIGINT id PK BIGINT actor_account_id FK BIGINT subject_account_id FK BIGINT subject_employee_id FK VARCHAR event_type DATETIME occurred_at }
 PROJECTS { BIGINT id PK VARCHAR code VARCHAR name BIGINT owner_department_id FK DATE start_date DATE expected_end_date DATE actual_completion_date VARCHAR status BOOLEAN is_active }
 PROJECT_DEPARTMENTS { BIGINT project_id PK FK BIGINT department_id PK FK DATETIME added_at }
```

Employee department membership is the department source of truth. A current membership has a null `end_date`; the service transaction closes the prior row before adding a new current row.

`active_employee_id` and `active_assignment_key` are generated MySQL columns backing unique constraints; they are not editable entity properties. Role assignment revocation is stored in `revoked_at` to preserve history. Password reset values are stored only as SHA-256 hashes. Login attempts contain only hashed email/IP keys.

Each project has exactly one non-null owner department enforced by the foreign key on `projects.owner_department_id`. The effective participant set is the owner plus zero or more additional rows in `project_departments`; this makes owner participation structural without circular foreign keys or privileged triggers. The service validates that API requests include the owner and writes project and additional participation changes in one transaction. Project visibility is based on organization-wide roles or the viewer's authorized/current participating department scope.
