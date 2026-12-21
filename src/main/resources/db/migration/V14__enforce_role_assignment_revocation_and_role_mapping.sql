ALTER TABLE employee_role_assignments
    DROP INDEX uk_active_employee_role_scope,
    DROP COLUMN active_assignment_key,
    ADD COLUMN revoked_at DATETIME NULL,
    ADD COLUMN active_assignment_key VARCHAR(100)
        GENERATED ALWAYS AS (CASE WHEN end_date IS NULL AND revoked_at IS NULL
            THEN CONCAT(employee_id,':',role_id,':',COALESCE(department_id,0)) ELSE NULL END) STORED,
    ADD CONSTRAINT uk_active_employee_role_scope UNIQUE(active_assignment_key);

DELETE rp FROM role_permissions rp
JOIN system_roles r ON r.id=rp.role_id
JOIN permissions p ON p.id=rp.permission_id
WHERE r.code='CHAIRMAN'
  AND p.code NOT IN ('ORGANIZATION_VIEW','DEPARTMENT_VIEW','EMPLOYEE_VIEW','EMPLOYEE_VIEW_ALL',
    'PROJECT_VIEW','TASK_VIEW','DOCUMENT_VIEW','PERFORMANCE_VIEW','REPORT_VIEW',
    'REPORT_ORGANIZATION_VIEW','AUDIT_VIEW');
INSERT IGNORE INTO role_permissions(role_id,permission_id,created_at)
SELECT r.id,p.id,NOW() FROM system_roles r JOIN permissions p
WHERE r.code='CHAIRMAN'
  AND p.code IN ('ORGANIZATION_VIEW','DEPARTMENT_VIEW','EMPLOYEE_VIEW','EMPLOYEE_VIEW_ALL',
    'PROJECT_VIEW','TASK_VIEW','DOCUMENT_VIEW','PERFORMANCE_VIEW','REPORT_VIEW',
    'REPORT_ORGANIZATION_VIEW','AUDIT_VIEW');
