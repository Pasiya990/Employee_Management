# SLECIC Management Platform implementation plan

## Phase 1 — Database foundation

Status: **Implemented and verified against the configured local MySQL database.**

Scope delivered: organizations, departments, employees, department membership history, Flyway migrations, REST controllers, validation and API/schema documentation. The repository contained no prior implementation plan or docs directory; this document records the plan compatible with the existing single Spring Boot application.

Verification: Flyway validated all five migrations, schema version 5 is current, Hibernate schema validation passed, and the four tables plus membership uniqueness/check constraints were confirmed in local MySQL. The health and employee/department read endpoints returned HTTP 200; invalid pagination returned HTTP 400. `./mvnw test` passes with health coverage and membership transfer unit coverage. CRUD database integration and rollback tests remain a coverage gap because Testcontainers/Docker is unavailable here.

## Phase 2 — Authentication and authorization

Status: **Implemented; core local verification complete, end-to-end account workflow tests pending.**

Delivered: BCrypt accounts linked to employees, server-side sessions, CSRF/CORS configuration, password reset tokens, login rate limiting, system roles/permissions, historical employee role assignments, department scope checks, security audit events, and protected Phase 1 APIs. No default account or password is created. Initial administrator provisioning is explicit and environment-driven.

Verification: migrations V6–V14 validated/applied to local MySQL; Hibernate schema validation passed; application startup, health, CSRF bootstrap and unauthenticated API rejection were checked. Unit and MVC tests cover password policy, principal permissions, employee department scope, role assignment safeguards, health, and membership transfer logic. Docker/Testcontainers is unavailable, so real login/logout, reset mail delivery, session expiry, and database rollback tests remain unverified. Configure SMTP and production cookie/CORS settings before deployment.

## Phase 4 — Project management

Status: **Implemented; Maven unit tests pass and Flyway/Hibernate startup validation passed against configured local MySQL.**

Delivered: project lifecycle API, unique project codes, owner and participating departments, search/filter/pagination, department-based visibility, and audit events. Task management is not included.

Verification: migration V15 applied and Hibernate schema validation passed. Project service and authorization unit tests passed. Database-backed rollback and live project search/pagination tests remain unverified.

## Later phases

Projects, tasks, documents, performance, notifications, and frontend work are not part of Phase 1.
