CREATE TABLE documents (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    uploaded_by_account_id BIGINT NOT NULL,
    owner_employee_id BIGINT,
    current_version INT NOT NULL DEFAULT 1,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_documents_uploader FOREIGN KEY (uploaded_by_account_id) REFERENCES user_accounts(id),
    CONSTRAINT fk_documents_owner FOREIGN KEY (owner_employee_id) REFERENCES employees(id),
    CONSTRAINT ck_documents_version CHECK (current_version > 0),
    CONSTRAINT ck_documents_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    INDEX idx_documents_status_created (status, created_at),
    INDEX idx_documents_owner (owner_employee_id),
    INDEX idx_documents_uploader (uploaded_by_account_id)
) ENGINE=InnoDB;

CREATE TABLE document_versions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    document_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_key CHAR(36) NOT NULL,
    media_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    sha256 CHAR(64) NOT NULL,
    uploaded_by_account_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_document_versions_document FOREIGN KEY (document_id) REFERENCES documents(id),
    CONSTRAINT fk_document_versions_uploader FOREIGN KEY (uploaded_by_account_id) REFERENCES user_accounts(id),
    CONSTRAINT uk_document_version_number UNIQUE (document_id, version_number),
    CONSTRAINT uk_document_storage_key UNIQUE (storage_key),
    CONSTRAINT ck_document_version_number CHECK (version_number > 0),
    CONSTRAINT ck_document_file_size CHECK (file_size > 0),
    INDEX idx_document_versions_created (document_id, created_at)
) ENGINE=InnoDB;

CREATE TABLE document_links (
    id BIGINT NOT NULL AUTO_INCREMENT,
    document_id BIGINT NOT NULL,
    resource_type VARCHAR(20) NOT NULL,
    resource_id BIGINT NOT NULL,
    linked_by_account_id BIGINT NOT NULL,
    linked_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_document_links_document FOREIGN KEY (document_id) REFERENCES documents(id),
    CONSTRAINT fk_document_links_actor FOREIGN KEY (linked_by_account_id) REFERENCES user_accounts(id),
    CONSTRAINT uk_document_resource UNIQUE (document_id, resource_type, resource_id),
    CONSTRAINT ck_document_resource_type CHECK (resource_type IN ('EMPLOYEE', 'DEPARTMENT', 'PROJECT', 'TASK')),
    INDEX idx_document_links_resource (resource_type, resource_id)
) ENGINE=InnoDB;

CREATE TABLE document_shares (
    id BIGINT NOT NULL AUTO_INCREMENT,
    document_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    permission VARCHAR(20) NOT NULL,
    granted_by_account_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_document_shares_document FOREIGN KEY (document_id) REFERENCES documents(id),
    CONSTRAINT fk_document_shares_employee FOREIGN KEY (employee_id) REFERENCES employees(id),
    CONSTRAINT fk_document_shares_grantor FOREIGN KEY (granted_by_account_id) REFERENCES user_accounts(id),
    CONSTRAINT uk_document_share_permission UNIQUE (document_id, employee_id, permission),
    CONSTRAINT ck_document_share_permission CHECK (permission IN ('READ', 'UPDATE', 'SHARE')),
    INDEX idx_document_shares_employee (employee_id, document_id)
) ENGINE=InnoDB;

INSERT IGNORE INTO permissions(code, description, module, created_at) VALUES
    ('DOCUMENT_UPDATE', 'Update document metadata and versions', 'DOCUMENTS', NOW()),
    ('DOCUMENT_SHARE', 'Manage explicit document access', 'DOCUMENTS', NOW());

INSERT IGNORE INTO role_permissions(role_id, permission_id, created_at)
SELECT r.id, p.id, NOW() FROM system_roles r JOIN permissions p
WHERE r.code IN ('CHAIRMAN', 'GENERAL_MANAGER') AND p.code IN ('DOCUMENT_UPDATE', 'DOCUMENT_SHARE');

INSERT IGNORE INTO role_permissions(role_id, permission_id, created_at)
SELECT r.id, p.id, NOW() FROM system_roles r JOIN permissions p
WHERE r.code = 'DEPARTMENT_HEAD' AND p.code IN ('DOCUMENT_UPDATE', 'DOCUMENT_SHARE');
