# Phase 1 database schema

All tables use InnoDB and auto-incrementing BIGINT primary keys. Times use DATETIME and date-only values use DATE. Flyway migrations are in `src/main/resources/db/migration`.

| Table | Key columns and rules |
|---|---|
| organizations | name VARCHAR(150) required; code VARCHAR(50) required and unique; optional address (500), contact email (255), contact phone (30); active flag; created/updated timestamps. |
| departments | organization_id required FK; name (150), code (50), description (500); unique (organization_id, code); active flag and timestamps. |
| employees | employee_number (50) and email (255) unique; names required; optional phone/job title; status constrained to ACTIVE, INACTIVE, ON_LEAVE, RESIGNED, TERMINATED; joined/left dates constrained so left is not earlier. |
| employee_department_memberships | employee and department required FKs; start date required; optional end date constrained not earlier than start; primary flag, transfer reason (500), and created timestamp. A generated nullable employee key and unique constraint allow at most one open membership per employee; a check requires open memberships to be primary. |

Indexes support organization status, department organization/status and name, employee name/status, and membership employee/date and department lookups. JPA links departments to organizations and memberships to employees/departments with lazy many-to-one relationships. The employees table intentionally has no department_id.

Membership overlap requires transactional enforcement. Transfer locks the employee row, closes its current membership, and inserts a replacement in one transaction. Initial membership creation is supported by the service operation. MySQL has no portable exclusion constraint for date-range overlap; direct database writes can bypass the overlap service rule.
