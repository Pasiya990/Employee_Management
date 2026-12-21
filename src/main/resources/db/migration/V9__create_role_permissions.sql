CREATE TABLE role_permissions (
 id BIGINT NOT NULL AUTO_INCREMENT,
 role_id BIGINT NOT NULL,
 permission_id BIGINT NOT NULL,
 created_at DATETIME NOT NULL,
 PRIMARY KEY(id),
 CONSTRAINT fk_role_permission_role FOREIGN KEY(role_id) REFERENCES system_roles(id),
 CONSTRAINT fk_role_permission_permission FOREIGN KEY(permission_id) REFERENCES permissions(id),
 CONSTRAINT uk_role_permission UNIQUE(role_id,permission_id),
 INDEX idx_role_permissions_permission(permission_id)
) ENGINE=InnoDB;
-- Organization-wide business roles receive the business permission catalog, never technical user/role administration.
INSERT IGNORE INTO role_permissions(role_id,permission_id,created_at)
SELECT r.id,p.id,NOW() FROM system_roles r JOIN permissions p
WHERE r.code='CHAIRMAN' AND p.module IN ('ORGANIZATION','DEPARTMENTS','EMPLOYEES','PROJECTS','TASKS','DOCUMENTS','PERFORMANCE','REPORTING','AUDIT');
INSERT IGNORE INTO role_permissions(role_id,permission_id,created_at)
SELECT r.id,p.id,NOW() FROM system_roles r JOIN permissions p
WHERE r.code='GENERAL_MANAGER' AND p.module IN ('ORGANIZATION','DEPARTMENTS','EMPLOYEES','PROJECTS','TASKS','DOCUMENTS','PERFORMANCE','REPORTING');
INSERT IGNORE INTO role_permissions(role_id,permission_id,created_at)
SELECT r.id,p.id,NOW() FROM system_roles r JOIN permissions p
WHERE r.code='DEPARTMENT_HEAD' AND p.code IN ('DEPARTMENT_VIEW','DEPARTMENT_MANAGE','EMPLOYEE_VIEW','EMPLOYEE_CREATE','EMPLOYEE_UPDATE','PROJECT_VIEW','PROJECT_CREATE','PROJECT_UPDATE','TASK_VIEW','TASK_CREATE','TASK_ASSIGN','TASK_UPDATE','TASK_APPROVE','TASK_REJECT','DOCUMENT_VIEW','DOCUMENT_UPLOAD','DOCUMENT_DOWNLOAD','PERFORMANCE_VIEW','PERFORMANCE_REVIEW','REPORT_VIEW','REPORT_DEPARTMENT_VIEW');
INSERT IGNORE INTO role_permissions(role_id,permission_id,created_at)
SELECT r.id,p.id,NOW() FROM system_roles r JOIN permissions p
WHERE r.code='EMPLOYEE' AND p.code IN ('EMPLOYEE_VIEW','TASK_VIEW','TASK_UPDATE','TASK_SUBMIT','DOCUMENT_VIEW','DOCUMENT_DOWNLOAD','PERFORMANCE_VIEW');
INSERT IGNORE INTO role_permissions(role_id,permission_id,created_at)
SELECT r.id,p.id,NOW() FROM system_roles r JOIN permissions p
WHERE r.code='SYSTEM_ADMIN' AND p.code IN ('USER_ACCOUNT_VIEW','USER_ACCOUNT_CREATE','USER_ACCOUNT_UPDATE','USER_ACCOUNT_DISABLE','USER_ACCOUNT_RESET_PASSWORD','ROLE_VIEW','ROLE_CREATE','ROLE_UPDATE','ROLE_ASSIGN','ROLE_REVOKE','PERMISSION_VIEW','PERMISSION_MANAGE');
