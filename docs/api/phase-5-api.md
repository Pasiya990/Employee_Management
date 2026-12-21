# Phase 5 Task API

All endpoints use `/api/v1/tasks`. Requests use the existing authenticated session and CSRF policy. Project access, department scope, assignee access, and owning Department Head approval are checked by the backend.

| Method / path | Permission | Behavior |
|---|---|---|
| GET `/tasks?search=&status=&priority=&departmentId=&projectId=&page=0&size=20` | TASK_VIEW | Lists permitted active tasks with filters and pagination. |
| GET `/tasks/{id}` | TASK_VIEW | Returns task details only when the caller has access. |
| POST `/tasks` | TASK_CREATE | Creates a project-linked or operational task (`projectId: null`), collaborators, assignees and optional lead. New tasks start as TODO. |
| PUT `/tasks/{id}` | TASK_UPDATE | Updates name, description, due date and priority. |
| PUT `/tasks/{id}/collaboration` | TASK_ASSIGN | Replaces collaborating departments and assignees and sets or clears the lead. |
| PATCH `/tasks/{id}/status` | TASK_UPDATE | Changes a permitted non-review status. COMPLETED, IN_REVIEW and REJECTED use dedicated routes. |
| POST `/tasks/{id}/submit-for-review` | TASK_SUBMIT | An assignee or task lead submits an IN_PROGRESS or REJECTED task. |
| POST `/tasks/{id}/approve` | TASK_APPROVE | The Department Head scoped to the owning department approves an IN_REVIEW task and completes it. |
| POST `/tasks/{id}/reject` | TASK_REJECT | The owning Department Head rejects an IN_REVIEW task. |
| PATCH `/tasks/{id}/deactivate` | TASK_UPDATE | Deactivates the task while retaining its record and history. |
| GET `/tasks/{id}/status-history` | TASK_VIEW | Returns ordered status history and actor IDs. |

Statuses: `TODO`, `IN_PROGRESS`, `BLOCKED`, `IN_REVIEW`, `REJECTED`, `COMPLETED`, `CANCELLED`. Priorities: `LOW`, `MEDIUM`, `HIGH`, `URGENT`. Completion cannot be set through the generic status endpoint and stores the approving employee and timestamp.

Assignees must be active employees with a current membership in the owning or a collaborating department. A task lead, when present, must also be an assignee. For project-linked tasks, the owner and collaborating departments must participate in that project.
