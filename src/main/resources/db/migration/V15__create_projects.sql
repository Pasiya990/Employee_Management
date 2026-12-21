CREATE TABLE projects (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(200) NOT NULL,
    code VARCHAR(50) NOT NULL,
    description VARCHAR(2000) NULL,
    objectives VARCHAR(4000) NULL,
    owner_department_id BIGINT NOT NULL,
    start_date DATE NOT NULL,
    expected_end_date DATE NOT NULL,
    actual_completion_date DATE NULL,
    status VARCHAR(30) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_projects_code UNIQUE (code),
    CONSTRAINT fk_projects_owner_department FOREIGN KEY (owner_department_id) REFERENCES departments(id),
    CONSTRAINT ck_projects_status CHECK (status IN ('PLANNED','ACTIVE','ON_HOLD','COMPLETED','CANCELLED')),
    CONSTRAINT ck_projects_dates CHECK (expected_end_date >= start_date),
    CONSTRAINT ck_projects_completion_date CHECK (actual_completion_date IS NULL OR actual_completion_date >= start_date),
    INDEX idx_projects_owner_status (owner_department_id, status, is_active)
) ENGINE=InnoDB;

CREATE TABLE project_departments (
    project_id BIGINT NOT NULL,
    department_id BIGINT NOT NULL,
    added_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (project_id, department_id),
    CONSTRAINT fk_project_departments_project FOREIGN KEY (project_id) REFERENCES projects(id),
    CONSTRAINT fk_project_departments_department FOREIGN KEY (department_id) REFERENCES departments(id),
    INDEX idx_project_departments_department (department_id, project_id)
) ENGINE=InnoDB;
