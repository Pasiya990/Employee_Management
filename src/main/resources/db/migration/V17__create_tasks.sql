CREATE TABLE tasks (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(4000) NULL,
    project_id BIGINT NULL,
    owner_department_id BIGINT NOT NULL,
    task_lead_employee_id BIGINT NULL,
    due_date DATE NULL,
    status VARCHAR(30) NOT NULL,
    priority VARCHAR(20) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    approved_by_employee_id BIGINT NULL,
    approved_at DATETIME NULL,
    created_by_employee_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_tasks_code UNIQUE (code),
    CONSTRAINT fk_tasks_project FOREIGN KEY (project_id) REFERENCES projects(id),
    CONSTRAINT fk_tasks_owner_department FOREIGN KEY (owner_department_id) REFERENCES departments(id),
    CONSTRAINT fk_tasks_lead FOREIGN KEY (task_lead_employee_id) REFERENCES employees(id),
    CONSTRAINT fk_tasks_approver FOREIGN KEY (approved_by_employee_id) REFERENCES employees(id),
    CONSTRAINT fk_tasks_creator FOREIGN KEY (created_by_employee_id) REFERENCES employees(id),
    CONSTRAINT ck_tasks_status CHECK (status IN ('TODO','IN_PROGRESS','BLOCKED','IN_REVIEW','REJECTED','COMPLETED','CANCELLED')),
    CONSTRAINT ck_tasks_priority CHECK (priority IN ('LOW','MEDIUM','HIGH','URGENT')),
    CONSTRAINT ck_tasks_completion_approval CHECK (status <> 'COMPLETED' OR (approved_by_employee_id IS NOT NULL AND approved_at IS NOT NULL)),
    INDEX idx_tasks_owner_status_active (owner_department_id, status, is_active),
    INDEX idx_tasks_project (project_id, status)
) ENGINE=InnoDB;

CREATE TABLE task_assignees (
    id BIGINT NOT NULL AUTO_INCREMENT,
    task_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    assigned_by_employee_id BIGINT NOT NULL,
    assigned_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_task_assignee UNIQUE (task_id, employee_id),
    CONSTRAINT fk_task_assignees_task FOREIGN KEY (task_id) REFERENCES tasks(id),
    CONSTRAINT fk_task_assignees_employee FOREIGN KEY (employee_id) REFERENCES employees(id),
    CONSTRAINT fk_task_assignees_actor FOREIGN KEY (assigned_by_employee_id) REFERENCES employees(id),
    INDEX idx_task_assignees_employee (employee_id, task_id)
) ENGINE=InnoDB;

CREATE TABLE task_collaborating_departments (
    task_id BIGINT NOT NULL,
    department_id BIGINT NOT NULL,
    PRIMARY KEY (task_id, department_id),
    CONSTRAINT fk_task_collaboration_task FOREIGN KEY (task_id) REFERENCES tasks(id),
    CONSTRAINT fk_task_collaboration_department FOREIGN KEY (department_id) REFERENCES departments(id),
    INDEX idx_task_collaboration_department (department_id, task_id)
) ENGINE=InnoDB;

CREATE TABLE task_status_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    task_id BIGINT NOT NULL,
    from_status VARCHAR(30) NULL,
    to_status VARCHAR(30) NOT NULL,
    actor_employee_id BIGINT NOT NULL,
    comment VARCHAR(500) NULL,
    changed_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_task_history_task FOREIGN KEY (task_id) REFERENCES tasks(id),
    CONSTRAINT fk_task_history_actor FOREIGN KEY (actor_employee_id) REFERENCES employees(id),
    INDEX idx_task_history_task_time (task_id, changed_at)
) ENGINE=InnoDB;
