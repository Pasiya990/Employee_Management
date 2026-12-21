# Phase 1–7 entity relationship diagram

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
 USER_ACCOUNTS ||--o{ DOCUMENTS : uploads
 EMPLOYEES o|--o{ DOCUMENTS : owns
 DOCUMENTS ||--|{ DOCUMENT_VERSIONS : versions
 USER_ACCOUNTS ||--o{ DOCUMENT_VERSIONS : uploads
 DOCUMENTS ||--o{ DOCUMENT_LINKS : links
 USER_ACCOUNTS ||--o{ DOCUMENT_LINKS : links
 DOCUMENTS ||--o{ DOCUMENT_SHARES : shares
 EMPLOYEES ||--o{ DOCUMENT_SHARES : receives
 USER_ACCOUNTS ||--o{ DOCUMENT_SHARES : grants
 USER_ACCOUNTS ||--o{ PERFORMANCE_REVIEW_PERIODS : configures
 PERFORMANCE_REVIEW_PERIODS ||--o{ PERFORMANCE_CRITERIA : defines
 PERFORMANCE_REVIEW_PERIODS ||--o{ PERFORMANCE_REVIEWS : groups
 EMPLOYEES ||--o{ PERFORMANCE_REVIEWS : receives
 DEPARTMENTS ||--o{ PERFORMANCE_REVIEWS : scopes
 PERFORMANCE_REVIEWS ||--o{ PERFORMANCE_EVALUATIONS : assesses
 USER_ACCOUNTS ||--o{ PERFORMANCE_EVALUATIONS : evaluates
 PERFORMANCE_EVALUATIONS ||--|{ PERFORMANCE_EVALUATION_SCORES : scores
 PERFORMANCE_CRITERIA ||--o{ PERFORMANCE_EVALUATION_SCORES : measures
 PERFORMANCE_REVIEWS ||--o{ PERFORMANCE_OBJECTIVES : tracks
 PERFORMANCE_REVIEWS ||--o{ PERFORMANCE_EVIDENCE : supports
 TASKS o|--o{ PERFORMANCE_EVIDENCE : contextualizes
 PROJECTS o|--o{ PERFORMANCE_EVIDENCE : contributes
 DOCUMENTS o|--o{ PERFORMANCE_EVIDENCE : documents
 PERFORMANCE_REVIEWS ||--o{ PERFORMANCE_REVIEW_HISTORY : records
 DEPARTMENTS ||--o{ PROJECTS : owns
 PROJECTS ||--o{ PROJECT_DEPARTMENTS : adds
 DEPARTMENTS ||--o{ PROJECT_DEPARTMENTS : participates
 PROJECTS o|--o{ TASKS : tracks
 DEPARTMENTS ||--o{ TASKS : owns
 TASKS ||--o{ TASK_ASSIGNEES : assigns
 EMPLOYEES ||--o{ TASK_ASSIGNEES : receives
 TASKS ||--o{ TASK_COLLABORATING_DEPARTMENTS : collaborates
 DEPARTMENTS ||--o{ TASK_COLLABORATING_DEPARTMENTS : participates
 TASKS ||--o{ TASK_STATUS_HISTORY : records
 EMPLOYEES ||--o{ TASK_STATUS_HISTORY : changes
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
 TASKS { BIGINT id PK VARCHAR code BIGINT project_id FK BIGINT owner_department_id FK BIGINT task_lead_employee_id FK VARCHAR status VARCHAR priority BIGINT approved_by_employee_id FK }
 TASK_ASSIGNEES { BIGINT id PK BIGINT task_id FK BIGINT employee_id FK BIGINT assigned_by_employee_id FK DATETIME assigned_at }
 TASK_COLLABORATING_DEPARTMENTS { BIGINT task_id PK FK BIGINT department_id PK FK }
 TASK_STATUS_HISTORY { BIGINT id PK BIGINT task_id FK VARCHAR from_status VARCHAR to_status BIGINT actor_employee_id FK DATETIME changed_at }
 DOCUMENTS { BIGINT id PK VARCHAR title VARCHAR description BIGINT uploaded_by_account_id FK BIGINT owner_employee_id FK INT current_version VARCHAR status DATETIME created_at }
 DOCUMENT_VERSIONS { BIGINT id PK BIGINT document_id FK INT version_number VARCHAR original_filename CHAR storage_key VARCHAR media_type BIGINT file_size CHAR sha256 BIGINT uploaded_by_account_id FK }
 DOCUMENT_LINKS { BIGINT id PK BIGINT document_id FK VARCHAR resource_type BIGINT resource_id BIGINT linked_by_account_id FK DATETIME linked_at }
 DOCUMENT_SHARES { BIGINT id PK BIGINT document_id FK BIGINT employee_id FK VARCHAR permission BIGINT granted_by_account_id FK DATETIME created_at }
 PERFORMANCE_REVIEW_PERIODS { BIGINT id PK VARCHAR name DATE starts_on DATE ends_on VARCHAR status BIGINT created_by_account_id FK }
 PERFORMANCE_CRITERIA { BIGINT id PK BIGINT period_id FK VARCHAR code DECIMAL weight_percent INT sort_order }
 PERFORMANCE_REVIEWS { BIGINT id PK BIGINT period_id FK BIGINT employee_id FK BIGINT department_id FK VARCHAR status BIGINT created_by_account_id FK }
 PERFORMANCE_EVALUATIONS { BIGINT id PK BIGINT review_id FK VARCHAR evaluation_type BIGINT evaluator_account_id FK DECIMAL overall_score DATETIME submitted_at }
 PERFORMANCE_EVALUATION_SCORES { BIGINT id PK BIGINT evaluation_id FK BIGINT criterion_id FK INT score DECIMAL weight_snapshot DECIMAL weighted_contribution }
 PERFORMANCE_OBJECTIVES { BIGINT id PK BIGINT review_id FK VARCHAR measure DECIMAL target_value DECIMAL current_value DECIMAL progress_percent VARCHAR status }
 PERFORMANCE_EVIDENCE { BIGINT id PK BIGINT review_id FK VARCHAR evidence_type BIGINT task_id FK BIGINT project_id FK BIGINT document_id FK VARCHAR contribution }
 PERFORMANCE_REVIEW_HISTORY { BIGINT id PK BIGINT review_id FK VARCHAR from_status VARCHAR to_status BIGINT actor_account_id FK DATETIME occurred_at }
```

Employee department membership is the department source of truth. A current membership has a null `end_date`; the service transaction closes the prior row before adding a new current row.

`active_employee_id` and `active_assignment_key` are generated MySQL columns backing unique constraints; they are not editable entity properties. Role assignment revocation is stored in `revoked_at` to preserve history. Password reset values are stored only as SHA-256 hashes. Login attempts contain only hashed email/IP keys.

Each project has exactly one non-null owner department enforced by the foreign key on `projects.owner_department_id`. The effective participant set is the owner plus zero or more additional rows in `project_departments`; this makes owner participation structural without circular foreign keys or privileged triggers. The service validates that API requests include the owner and writes project and additional participation changes in one transaction. Project visibility is based on organization-wide roles or the viewer's authorized/current participating department scope.

Tasks may optionally reference a project, have one owning department, additional collaborating departments, assignees and an optional lead. Only the owning Department Head may approve completion. Status changes are retained in `task_status_history` and recorded through the shared security audit service.

Documents store metadata in MySQL and file bytes in configurable filesystem storage. Every upload creates a new immutable `document_versions` row with a generated UUID storage key, checksum and unique per-document version number. `document_links` points to an employee, department, project or task using a checked resource type and resource ID; these polymorphic IDs are validated by the service because a single relational foreign key cannot target four tables. `document_shares` grants explicit READ, UPDATE or SHARE rights to an employee. Deactivation changes document status and retains all versions. Document activity is recorded as append-only `security_audit_events` rows.

Performance criteria and percentage weights are configured per review period and become immutable when the period opens. Each review is unique per employee and period and retains the department scope at creation. Self and manager evaluation rows are immutable after submission; their criterion score rows snapshot the weight and weighted contribution so the overall score can be explained later. Objectives store measurable targets and progress. Evidence links to tasks, projects or documents where applicable and records complexity, responsibility, delivery, outcome and contribution context; task state does not itself alter employee scores. Document evidence uses existing document access checks. Review status changes are retained in `performance_review_history` and the shared security audit log.
