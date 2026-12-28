-- Restrict employee management permissions exclusively to SYSTEM_ADMIN.
-- CHAIRMAN, GENERAL_MANAGER, and DEPARTMENT_HEAD retain EMPLOYEE_VIEW only.

INSERT IGNORE INTO role_permissions (role_id, permission_id, created_at)
SELECT r.id, p.id, NOW()
FROM system_roles r
JOIN permissions p
WHERE r.code = 'SYSTEM_ADMIN'
  AND p.code IN (
      'EMPLOYEE_VIEW',
      'EMPLOYEE_CREATE',
      'EMPLOYEE_UPDATE',
      'EMPLOYEE_DEACTIVATE'
  );

DELETE rp
FROM role_permissions rp
JOIN system_roles r ON r.id = rp.role_id
JOIN permissions p ON p.id = rp.permission_id
WHERE r.code IN ('CHAIRMAN', 'GENERAL_MANAGER', 'DEPARTMENT_HEAD')
  AND p.code IN (
      'EMPLOYEE_CREATE',
      'EMPLOYEE_UPDATE',
      'EMPLOYEE_DEACTIVATE'
  );
