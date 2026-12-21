CREATE TABLE performance_review_periods (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(150) NOT NULL,
    starts_on DATE NOT NULL,
    ends_on DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_by_account_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_performance_period_name UNIQUE (name),
    CONSTRAINT fk_performance_period_creator FOREIGN KEY (created_by_account_id) REFERENCES user_accounts(id),
    CONSTRAINT ck_performance_period_status CHECK (status IN ('DRAFT','OPEN','CLOSED')),
    CONSTRAINT ck_performance_period_dates CHECK (ends_on >= starts_on),
    INDEX idx_performance_period_status_dates (status, starts_on, ends_on)
) ENGINE=InnoDB;

CREATE TABLE performance_criteria (
    id BIGINT NOT NULL AUTO_INCREMENT,
    period_id BIGINT NOT NULL,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    weight_percent DECIMAL(5,2) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_performance_criteria_period FOREIGN KEY (period_id) REFERENCES performance_review_periods(id),
    CONSTRAINT uk_performance_criteria_code UNIQUE (period_id, code),
    CONSTRAINT ck_performance_criteria_weight CHECK (weight_percent > 0 AND weight_percent <= 100),
    INDEX idx_performance_criteria_period_order (period_id, sort_order, id)
) ENGINE=InnoDB;

CREATE TABLE performance_reviews (
    id BIGINT NOT NULL AUTO_INCREMENT,
    period_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    department_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    created_by_account_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_performance_reviews_period FOREIGN KEY (period_id) REFERENCES performance_review_periods(id),
    CONSTRAINT fk_performance_reviews_employee FOREIGN KEY (employee_id) REFERENCES employees(id),
    CONSTRAINT fk_performance_reviews_department FOREIGN KEY (department_id) REFERENCES departments(id),
    CONSTRAINT fk_performance_reviews_creator FOREIGN KEY (created_by_account_id) REFERENCES user_accounts(id),
    CONSTRAINT uk_performance_review_employee_period UNIQUE (period_id, employee_id),
    CONSTRAINT ck_performance_review_status CHECK (status IN ('DRAFT','SELF_SUBMITTED','EVALUATED','APPROVED')),
    INDEX idx_performance_reviews_department_status (department_id, status, period_id),
    INDEX idx_performance_reviews_employee_period (employee_id, period_id)
) ENGINE=InnoDB;

CREATE TABLE performance_evaluations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    review_id BIGINT NOT NULL,
    evaluation_type VARCHAR(20) NOT NULL,
    evaluator_account_id BIGINT NOT NULL,
    overall_score DECIMAL(4,2) NOT NULL,
    summary VARCHAR(2000) NOT NULL,
    strengths VARCHAR(2000),
    improvement_areas VARCHAR(2000),
    development_recommendations VARCHAR(2000),
    submitted_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_performance_evaluations_review FOREIGN KEY (review_id) REFERENCES performance_reviews(id),
    CONSTRAINT fk_performance_evaluations_evaluator FOREIGN KEY (evaluator_account_id) REFERENCES user_accounts(id),
    CONSTRAINT uk_performance_evaluation_type UNIQUE (review_id, evaluation_type),
    CONSTRAINT ck_performance_evaluation_type CHECK (evaluation_type IN ('SELF','MANAGER')),
    CONSTRAINT ck_performance_evaluation_score CHECK (overall_score >= 1 AND overall_score <= 5),
    INDEX idx_performance_evaluations_review_date (review_id, submitted_at)
) ENGINE=InnoDB;

CREATE TABLE performance_evaluation_scores (
    id BIGINT NOT NULL AUTO_INCREMENT,
    evaluation_id BIGINT NOT NULL,
    criterion_id BIGINT NOT NULL,
    score INT NOT NULL,
    weight_snapshot DECIMAL(5,2) NOT NULL,
    weighted_contribution DECIMAL(7,4) NOT NULL,
    comment VARCHAR(1000),
    PRIMARY KEY (id),
    CONSTRAINT fk_performance_scores_evaluation FOREIGN KEY (evaluation_id) REFERENCES performance_evaluations(id),
    CONSTRAINT fk_performance_scores_criterion FOREIGN KEY (criterion_id) REFERENCES performance_criteria(id),
    CONSTRAINT uk_performance_score_criterion UNIQUE (evaluation_id, criterion_id),
    CONSTRAINT ck_performance_score_range CHECK (score BETWEEN 1 AND 5),
    CONSTRAINT ck_performance_score_weight CHECK (weight_snapshot > 0 AND weight_snapshot <= 100),
    INDEX idx_performance_scores_criterion (criterion_id)
) ENGINE=InnoDB;

CREATE TABLE performance_objectives (
    id BIGINT NOT NULL AUTO_INCREMENT,
    review_id BIGINT NOT NULL,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    measure VARCHAR(150) NOT NULL,
    target_value DECIMAL(15,4) NOT NULL,
    current_value DECIMAL(15,4) NOT NULL DEFAULT 0,
    unit VARCHAR(50) NOT NULL,
    progress_percent DECIMAL(5,2) NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    created_by_account_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_performance_objectives_review FOREIGN KEY (review_id) REFERENCES performance_reviews(id),
    CONSTRAINT fk_performance_objectives_creator FOREIGN KEY (created_by_account_id) REFERENCES user_accounts(id),
    CONSTRAINT ck_performance_objective_target CHECK (target_value > 0 AND current_value >= 0),
    CONSTRAINT ck_performance_objective_progress CHECK (progress_percent >= 0 AND progress_percent <= 100),
    CONSTRAINT ck_performance_objective_status CHECK (status IN ('OPEN','ACHIEVED','CANCELLED')),
    INDEX idx_performance_objectives_review_status (review_id, status)
) ENGINE=InnoDB;

CREATE TABLE performance_evidence (
    id BIGINT NOT NULL AUTO_INCREMENT,
    review_id BIGINT NOT NULL,
    evidence_type VARCHAR(20) NOT NULL,
    task_id BIGINT NULL,
    project_id BIGINT NULL,
    document_id BIGINT NULL,
    contribution VARCHAR(2000) NOT NULL,
    complexity_context VARCHAR(1000),
    responsibility_context VARCHAR(1000),
    outcome_context VARCHAR(1000),
    delivery_context VARCHAR(1000),
    recorded_by_account_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_performance_evidence_review FOREIGN KEY (review_id) REFERENCES performance_reviews(id),
    CONSTRAINT fk_performance_evidence_task FOREIGN KEY (task_id) REFERENCES tasks(id),
    CONSTRAINT fk_performance_evidence_project FOREIGN KEY (project_id) REFERENCES projects(id),
    CONSTRAINT fk_performance_evidence_document FOREIGN KEY (document_id) REFERENCES documents(id),
    CONSTRAINT fk_performance_evidence_actor FOREIGN KEY (recorded_by_account_id) REFERENCES user_accounts(id),
    CONSTRAINT ck_performance_evidence_type CHECK (evidence_type IN ('TASK','PROJECT','DOCUMENT','OTHER')),
    CONSTRAINT ck_performance_evidence_reference CHECK (
        (evidence_type = 'TASK' AND task_id IS NOT NULL AND project_id IS NULL AND document_id IS NULL) OR
        (evidence_type = 'PROJECT' AND project_id IS NOT NULL AND task_id IS NULL AND document_id IS NULL) OR
        (evidence_type = 'DOCUMENT' AND document_id IS NOT NULL AND task_id IS NULL AND project_id IS NULL) OR
        (evidence_type = 'OTHER' AND task_id IS NULL AND project_id IS NULL AND document_id IS NULL)
    ),
    INDEX idx_performance_evidence_review_date (review_id, created_at),
    INDEX idx_performance_evidence_task (task_id),
    INDEX idx_performance_evidence_project (project_id),
    INDEX idx_performance_evidence_document (document_id)
) ENGINE=InnoDB;

CREATE TABLE performance_review_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    review_id BIGINT NOT NULL,
    from_status VARCHAR(30) NULL,
    to_status VARCHAR(30) NOT NULL,
    actor_account_id BIGINT NOT NULL,
    details VARCHAR(500),
    occurred_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_performance_history_review FOREIGN KEY (review_id) REFERENCES performance_reviews(id),
    CONSTRAINT fk_performance_history_actor FOREIGN KEY (actor_account_id) REFERENCES user_accounts(id),
    CONSTRAINT ck_performance_history_status CHECK (to_status IN ('DRAFT','SELF_SUBMITTED','EVALUATED','APPROVED')),
    INDEX idx_performance_history_review_time (review_id, occurred_at, id)
) ENGINE=InnoDB;

INSERT IGNORE INTO permissions(code, description, module, created_at) VALUES
    ('PERFORMANCE_MANAGE', 'Manage review periods and criteria', 'PERFORMANCE', NOW()),
    ('PERFORMANCE_SELF_ASSESS', 'Submit own performance self-assessment', 'PERFORMANCE', NOW()),
    ('PERFORMANCE_EVALUATE', 'Create and evaluate scoped performance reviews', 'PERFORMANCE', NOW()),
    ('PERFORMANCE_APPROVE', 'Approve completed performance evaluations', 'PERFORMANCE', NOW());

INSERT IGNORE INTO role_permissions(role_id, permission_id, created_at)
SELECT r.id, p.id, NOW() FROM system_roles r JOIN permissions p
WHERE r.code IN ('CHAIRMAN','GENERAL_MANAGER')
  AND p.code IN ('PERFORMANCE_MANAGE','PERFORMANCE_EVALUATE','PERFORMANCE_APPROVE','PERFORMANCE_SELF_ASSESS');

INSERT IGNORE INTO role_permissions(role_id, permission_id, created_at)
SELECT r.id, p.id, NOW() FROM system_roles r JOIN permissions p
WHERE r.code = 'DEPARTMENT_HEAD' AND p.code IN ('PERFORMANCE_EVALUATE','PERFORMANCE_SELF_ASSESS');

INSERT IGNORE INTO role_permissions(role_id, permission_id, created_at)
SELECT r.id, p.id, NOW() FROM system_roles r JOIN permissions p
WHERE r.code = 'EMPLOYEE' AND p.code IN ('PERFORMANCE_SELF_ASSESS');
