# Phase 1 API

JSON APIs are rooted at `/api/v1`. Bean validation failures return HTTP 400 with an `error` and field `details`; missing resources return 404; business conflicts return 409.

| Method / endpoint | Purpose | Success |
|---|---|---|
| GET `/organization` | Read active organization | 200 organization object |
| PUT `/organization` | Create or update active organization | 200 organization object |
| GET `/departments?active=true&page=0&size=20` | Paged department list; active filter optional | 200 page of department views |
| GET `/departments/{id}` | Read department | 200 department view |
| POST `/departments` | Create department with organizationId, name, code and optional description | 201 department view |
| PUT `/departments/{id}` | Update department | 200 department view |
| PATCH `/departments/{id}/status` | Set `{"active":false}` | 200 department view |
| GET `/employees?search=E-1&status=ACTIVE&departmentId=1&page=0&size=20` | Paged employee search/filter | 200 page of employee views |
| GET `/employees/{id}` | Read employee | 200 employee view |
| POST `/employees` | Create employee and initial department membership | 201 employee view |
| PUT `/employees/{id}` | Update employee | 200 employee view |
| PATCH `/employees/{id}/status` | Set `{"status":"ON_LEAVE"}` | 200 employee view |
| POST `/employees/{employeeId}/department-transfer` | Transfer using `{"new_department_id":2,"transfer_date":"2026-12-17","reason":"Reassignment"}` | 200 current membership view |
| GET `/employees/{employeeId}/department-history` | Read memberships newest first | 200 array of history views |

Employee create example: `{"employeeNumber":"E-100","firstName":"Asha","lastName":"Perera","email":"asha@example.org","employmentStatus":"ACTIVE","dateJoined":"2026-01-01","departmentId":1}`. Employee update uses the same fields except `departmentId`. Department example: `{"organizationId":1,"name":"Finance","code":"FIN"}`. Organization example: `{"name":"SLECIC","code":"SLECIC"}`.

Duplicate organization code, department code within an organization, employee number, or email returns 409. Invalid values and date rules return 400 (date business validation currently uses 409). Unknown IDs return 404. Create operations return 201; other successful mutations return 200.
