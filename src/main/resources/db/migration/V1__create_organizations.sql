CREATE TABLE organizations (
 id BIGINT NOT NULL AUTO_INCREMENT,
 name VARCHAR(150) NOT NULL,
 code VARCHAR(50) NOT NULL,
 address VARCHAR(500),
 contact_email VARCHAR(255),
 contact_phone VARCHAR(30),
 is_active BOOLEAN NOT NULL DEFAULT TRUE,
 created_at DATETIME NOT NULL,
 updated_at DATETIME NOT NULL,
 PRIMARY KEY (id), CONSTRAINT uk_organizations_code UNIQUE (code), INDEX idx_organizations_active (is_active)
) ENGINE=InnoDB;
