# Phase 4 Project API

All endpoints use `/api/v1/projects`. Unsafe requests require the configured CSRF token. Project visibility is enforced by the backend based on the caller's role and department scope.

| Method / path | Permission | Behavior |
|---|---|---|
| GET `/projects?search=&status=&departmentId=&page=0&size=20` | PROJECT_VIEW | Lists active projects with optional name/code search, status and participating department filters, and pagination. |
| GET `/projects/{id}` | PROJECT_VIEW | Returns project details only when visible to the caller. |
| POST `/projects` | PROJECT_CREATE | Creates a project and its participating department links transactionally. The owner department must appear in `participatingDepartmentIds`. |
| PUT `/projects/{id}` | PROJECT_UPDATE | Updates project details, dates and owner department. The new owner is added as a participant if needed. |
| PUT `/projects/{id}/departments` | PROJECT_UPDATE | Replaces participating departments. The owning department must remain included. |
| PATCH `/projects/{id}/status` | PROJECT_UPDATE | Applies a valid lifecycle transition. Completed projects require `actualCompletionDate`. |
| PATCH `/projects/{id}/deactivate` | PROJECT_DELETE | Marks the project inactive while retaining its record and status. |

Create body:

```json
{
  "name": "Core operations renewal",
  "code": "OPS-2027-01",
  "description": "Renew core operating processes",
  "objectives": "Improve service reliability",
  "ownerDepartmentId": 1,
  "participatingDepartmentIds": [1, 2],
  "startDate": "2027-01-15",
  "expectedEndDate": "2027-10-31",
  "actualCompletionDate": null,
  "status": "PLANNED"
}
```

Statuses: `PLANNED`, `ACTIVE`, `ON_HOLD`, `COMPLETED`, `CANCELLED`. Valid transitions are PLANNED → ACTIVE/CANCELLED, ACTIVE → ON_HOLD/COMPLETED/CANCELLED, and ON_HOLD → ACTIVE/CANCELLED. COMPLETED and CANCELLED are terminal. Project codes are unique.

Chairman and General Manager have organization-wide visibility. Department Heads see projects intersecting their authorized departments. Employees see projects participating through their current department membership. SYSTEM_ADMIN has no implicit project access.
