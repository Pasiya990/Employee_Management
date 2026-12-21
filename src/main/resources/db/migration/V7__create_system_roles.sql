CREATE TABLE system_roles (
 id BIGINT NOT NULL AUTO_INCREMENT,
 name VARCHAR(100) NOT NULL,
 code VARCHAR(100) NOT NULL,
 description VARCHAR(500),
 is_system_role BOOLEAN NOT NULL DEFAULT FALSE,
 is_active BOOLEAN NOT NULL DEFAULT TRUE,
 created_at DATETIME NOT NULL,
 updated_at DATETIME NOT NULL,
 PRIMARY KEY (id), CONSTRAINT uk_system_roles_code UNIQUE(code), INDEX idx_system_roles_active (is_active)
) ENGINE=InnoDB;
INSERT INTO system_roles(name,code,description,is_system_role,is_active,created_at,updated_at) VALUES
('Chairman','CHAIRMAN','Organization-wide business oversight',TRUE,TRUE,NOW(),NOW()),
('General Manager','GENERAL_MANAGER','Organization-wide operational access',TRUE,TRUE,NOW(),NOW()),
('Department Head','DEPARTMENT_HEAD','Department-scoped management',TRUE,TRUE,NOW(),NOW()),
('Employee','EMPLOYEE','Standard employee access',TRUE,TRUE,NOW(),NOW()),
('System Administrator','SYSTEM_ADMIN','Technical administration without automatic business data access',TRUE,TRUE,NOW(),NOW())
ON DUPLICATE KEY UPDATE code=VALUES(code);
