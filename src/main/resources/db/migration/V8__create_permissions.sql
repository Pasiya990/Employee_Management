CREATE TABLE permissions (
 id BIGINT NOT NULL AUTO_INCREMENT,
 code VARCHAR(150) NOT NULL,
 description VARCHAR(500),
 module VARCHAR(100) NOT NULL,
 created_at DATETIME NOT NULL,
 PRIMARY KEY(id), CONSTRAINT uk_permissions_code UNIQUE(code), INDEX idx_permissions_module(module)
) ENGINE=InnoDB;
INSERT IGNORE INTO permissions(code,description,module,created_at) VALUES
('ORGANIZATION_VIEW','View organization information','ORGANIZATION',NOW()),('ORGANIZATION_MANAGE','Manage organization information','ORGANIZATION',NOW()),
('DEPARTMENT_VIEW','View departments','DEPARTMENTS',NOW()),('DEPARTMENT_CREATE','Create departments','DEPARTMENTS',NOW()),('DEPARTMENT_UPDATE','Update departments','DEPARTMENTS',NOW()),('DEPARTMENT_DEACTIVATE','Deactivate departments','DEPARTMENTS',NOW()),('DEPARTMENT_MANAGE','Manage department operations','DEPARTMENTS',NOW()),
('EMPLOYEE_VIEW','View permitted employee profiles','EMPLOYEES',NOW()),('EMPLOYEE_CREATE','Create employees','EMPLOYEES',NOW()),('EMPLOYEE_UPDATE','Update employees','EMPLOYEES',NOW()),('EMPLOYEE_DEACTIVATE','Deactivate employees','EMPLOYEES',NOW()),('EMPLOYEE_VIEW_ALL','View all employee profiles','EMPLOYEES',NOW()),
('USER_ACCOUNT_VIEW','View user accounts','USER_ACCOUNTS',NOW()),('USER_ACCOUNT_CREATE','Create user accounts','USER_ACCOUNTS',NOW()),('USER_ACCOUNT_UPDATE','Update user accounts','USER_ACCOUNTS',NOW()),('USER_ACCOUNT_DISABLE','Disable user accounts','USER_ACCOUNTS',NOW()),('USER_ACCOUNT_RESET_PASSWORD','Reset user passwords','USER_ACCOUNTS',NOW()),
('ROLE_VIEW','View roles','SECURITY',NOW()),('ROLE_CREATE','Create roles','SECURITY',NOW()),('ROLE_UPDATE','Update roles','SECURITY',NOW()),('ROLE_ASSIGN','Assign roles','SECURITY',NOW()),('ROLE_REVOKE','Revoke role assignments','SECURITY',NOW()),('PERMISSION_VIEW','View permissions','SECURITY',NOW()),('PERMISSION_MANAGE','Manage role permissions','SECURITY',NOW()),
('PROJECT_VIEW','View projects','PROJECTS',NOW()),('PROJECT_CREATE','Create projects','PROJECTS',NOW()),('PROJECT_UPDATE','Update projects','PROJECTS',NOW()),('PROJECT_DELETE','Delete projects','PROJECTS',NOW()),
('TASK_VIEW','View permitted tasks','TASKS',NOW()),('TASK_CREATE','Create tasks','TASKS',NOW()),('TASK_ASSIGN','Assign tasks','TASKS',NOW()),('TASK_UPDATE','Update tasks','TASKS',NOW()),('TASK_SUBMIT','Submit tasks','TASKS',NOW()),('TASK_APPROVE','Approve tasks','TASKS',NOW()),('TASK_REJECT','Reject tasks','TASKS',NOW()),
('DOCUMENT_VIEW','View permitted documents','DOCUMENTS',NOW()),('DOCUMENT_UPLOAD','Upload documents','DOCUMENTS',NOW()),('DOCUMENT_DOWNLOAD','Download permitted documents','DOCUMENTS',NOW()),('DOCUMENT_DELETE','Delete documents','DOCUMENTS',NOW()),
('PERFORMANCE_VIEW','View permitted performance information','PERFORMANCE',NOW()),('PERFORMANCE_REVIEW','Review performance','PERFORMANCE',NOW()),
('REPORT_VIEW','View reports','REPORTING',NOW()),('REPORT_ORGANIZATION_VIEW','View organization-wide reports','REPORTING',NOW()),('REPORT_DEPARTMENT_VIEW','View department reports','REPORTING',NOW()),('AUDIT_VIEW','View audit records','AUDIT',NOW());
