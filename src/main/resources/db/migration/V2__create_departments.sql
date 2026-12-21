CREATE TABLE departments (
 id BIGINT NOT NULL AUTO_INCREMENT,
 organization_id BIGINT NOT NULL,
 name VARCHAR(150) NOT NULL,
 code VARCHAR(50) NOT NULL,
 description VARCHAR(500),
 is_active BOOLEAN NOT NULL DEFAULT TRUE,
 created_at DATETIME NOT NULL,
 updated_at DATETIME NOT NULL,
 PRIMARY KEY (id), CONSTRAINT fk_departments_organization FOREIGN KEY (organization_id) REFERENCES organizations(id),
 CONSTRAINT uk_departments_org_code UNIQUE (organization_id, code), INDEX idx_departments_org_active (organization_id, is_active), INDEX idx_departments_name (name)
) ENGINE=InnoDB;
