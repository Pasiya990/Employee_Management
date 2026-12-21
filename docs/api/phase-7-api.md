# Phase 7 — Performance API

Base path: `/api/v1/performance`. Endpoints require an authenticated session. Every review read and write is authorized on the backend against the employee, the review's department snapshot and the caller's explicit performance permissions.

## Review periods and criteria

| Method | Path | Permission | Description |
| --- | --- | --- | --- |
| `GET` | `/periods` | `PERFORMANCE_VIEW` | List periods and criteria. |
| `POST` | `/periods` | `PERFORMANCE_MANAGE` | Create a DRAFT period. Body: `{name, startsOn, endsOn}`. |
| `PUT` | `/periods/{periodId}` | `PERFORMANCE_MANAGE` | Edit a DRAFT period. |
| `POST` | `/periods/{periodId}/open` | `PERFORMANCE_MANAGE` | Open after criterion weights total exactly 100%. |
| `POST` | `/periods/{periodId}/close` | `PERFORMANCE_MANAGE` | Close after all reviews are approved. |
| `POST` | `/periods/{periodId}/criteria` | `PERFORMANCE_MANAGE` | Add criterion with code, name, optional description, percentage weight and sort order. |
| `PUT` | `/periods/{periodId}/criteria/{criterionId}` | `PERFORMANCE_MANAGE` | Edit a criterion while the period is DRAFT. |
| `DELETE` | `/periods/{periodId}/criteria/{criterionId}` | `PERFORMANCE_MANAGE` | Remove a criterion while the period is DRAFT. |

## Reviews and evaluations

| Method | Path | Permission | Description |
| --- | --- | --- | --- |
| `GET` | `/reviews` | `PERFORMANCE_VIEW` | Search by employee name/number; filter by period, status and department; paginate with `page` and `size` (max 100). Results are visibility-scoped. |
| `POST` | `/reviews` | `PERFORMANCE_EVALUATE` | Create one review for `{periodId, employeeId, departmentId}`. A Department Head is limited to a current employee in their scoped department. |
| `GET` | `/reviews/{reviewId}` | `PERFORMANCE_VIEW` | Retrieve permitted review, self/manager evaluations, objectives, evidence and status history. |
| `POST` | `/reviews/{reviewId}/self-assessment` | `PERFORMANCE_SELF_ASSESS` | Submit employee's assessment. Body: summary, optional strengths/improvement/recommendations, and one `{criterionId, score, comment}` for every criterion. |
| `POST` | `/reviews/{reviewId}/evaluation` | `PERFORMANCE_EVALUATE` | Submit scoped Department Head or organization-wide manager evaluation with the same body shape. Requires self-assessment first. |
| `POST` | `/reviews/{reviewId}/approve` | `PERFORMANCE_APPROVE` | Approve an evaluated review; Chairman or General Manager only. |
| `GET` | `/reviews/{reviewId}/history` | `PERFORMANCE_VIEW` | List append-only review status transitions. |

## Objectives and evidence

| Method | Path | Permission | Description |
| --- | --- | --- | --- |
| `POST` | `/reviews/{reviewId}/objectives` | `PERFORMANCE_SELF_ASSESS` or `PERFORMANCE_EVALUATE` | Add a measurable objective with name, measure, target/current value and unit. |
| `PUT` | `/reviews/{reviewId}/objectives/{objectiveId}` | `PERFORMANCE_SELF_ASSESS` or `PERFORMANCE_EVALUATE` | Update progress/definition while the review is still editable. Progress is `min(current/target × 100, 100)`. |
| `POST` | `/reviews/{reviewId}/evidence` | `PERFORMANCE_SELF_ASSESS` or `PERFORMANCE_EVALUATE` | Record `TASK`, `PROJECT`, `DOCUMENT` or `OTHER` evidence, contribution and contextual complexity, responsibility, outcome and delivery notes. Supply only the matching resource ID (`taskId`, `projectId` or `documentId`). Task evidence must reference a task assigned to the reviewed employee or name them as lead. Document evidence requires the caller to already have document access. |

Reviews move DRAFT → SELF_SUBMITTED → EVALUATED → APPROVED. Criteria are locked once a period opens; submitted evaluation rows and their weight snapshots are not editable through the API. Scores use a 1–5 scale and the explainable formula `Σ(score × weight%)`, rounded to two decimals. The service does not calculate employee performance from task counts or infer failure from BLOCKED/REJECTED task status. Reviewers record context and select criterion scores themselves.

Employees can view their own records. Department Heads can view/evaluate only reviews in their assigned department scope. Chairman and General Manager receive organization-wide visibility through `PERFORMANCE_VIEW` and can approve through `PERFORMANCE_APPROVE`. System Administrators receive no performance permissions by default.

## Error behavior

The existing exception handler returns `400` for invalid input or lifecycle transitions, `403` for unauthorized actions, `404` for missing records, and `409` for duplicate period names/reviews or criterion codes. Closing a period with any review not APPROVED returns `400`.
