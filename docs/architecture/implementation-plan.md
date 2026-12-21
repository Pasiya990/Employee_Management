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

Status: **Implemented; unit tests pass. Persistence integration tests are present but skipped when Docker is unavailable.**

Delivered: project lifecycle API, unique project codes, owner and participating departments, search/filter/pagination, department-based visibility, and audit events. Task management is not included.

Verification: migrations V15–V16 applied and Hibernate schema validation passed against configured local MySQL. Project service and authorization unit tests passed. The Testcontainers/MySQL persistence integration test suite was skipped in this environment because Docker was unavailable, so its transaction rollback and search/filter/pagination tests did not execute locally.

## Phase 5 — Task management

Status: **Implemented and verified.**

Delivered: operational and project-linked tasks, department collaboration, assignees and task leads, lifecycle transitions, owning Department Head approval, status history, authorization scope checks, and audit events.

Verification: migration V17 and JPA mappings were exercised by the MySQL Testcontainers integration suite. `./mvnw test` passed with all tests executed.

## Phase 6 — Document management

Status: **Implemented and verified.**

Delivered: document metadata and immutable versions, configurable local filesystem storage, type/size validation, links to employees/departments/projects/tasks, explicit employee shares, soft deactivation, scoped access checks and audit events. See [`docs/api/phase-6-api.md`](../api/phase-6-api.md). Migration V18 adds document metadata, versions, links, shares, checks/indexes, and `DOCUMENT_UPDATE`/`DOCUMENT_SHARE` permissions. Object storage can replace the filesystem adapter later by implementing the storage boundary.

Verification: `./mvnw test` passed with 59 tests, no failures/errors/skips. MySQL 8.4 Testcontainers exercised V18, file metadata, version persistence, rollback cleanup, search/pagination, sharing, department scope, invalid files, soft deactivation and audit events.

## Phase 7 — Performance management

Not started.

## Later phases

Performance, notifications and frontend work remain outside completed Phases 1–6.

## Phase 7 — Performance management

Status: **Implemented and verified.**

Delivered: configurable review periods and weighted criteria, employee self-assessments, scoped manager evaluations, organization-wide approval, measurable objectives, contextual task/project/document/other evidence, immutable evaluation snapshots, review status history and audit events. No automated or AI employee scoring is used. Migration V19 adds the performance tables and permissions. See [`docs/api/phase-7-api.md`](../api/phase-7-api.md).

Verification: `./mvnw -Dtest=PerformanceScoreCalculatorTest,PerformancePersistenceIntegrationTest test` passed with 7 tests, no failures/errors/skips. Full `./mvnw test` passed with 66 tests, no failures/errors/skips. MySQL 8.4 Testcontainers applied V19 and exercised lifecycle, department/self access, task/document evidence, audit history and rollback.
