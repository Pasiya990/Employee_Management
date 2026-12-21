CREATE TABLE employees (
 id BIGINT NOT NULL AUTO_INCREMENT,
 employee_number VARCHAR(50) NOT NULL,
 first_name VARCHAR(100) NOT NULL,
 last_name VARCHAR(100) NOT NULL,
 email VARCHAR(255) NOT NULL,
 phone VARCHAR(30),
 job_title VARCHAR(150),
 employment_status VARCHAR(30) NOT NULL,
 date_joined DATE NOT NULL,
 date_left DATE,
 created_at DATETIME NOT NULL,
 updated_at DATETIME NOT NULL,
 PRIMARY KEY (id), CONSTRAINT uk_employees_number UNIQUE(employee_number), CONSTRAINT uk_employees_email UNIQUE(email),
 CONSTRAINT ck_employee_status CHECK (employment_status IN ('ACTIVE','INACTIVE','ON_LEAVE','RESIGNED','TERMINATED')),
 CONSTRAINT ck_employee_dates CHECK (date_left IS NULL OR date_left >= date_joined), INDEX idx_employees_name (last_name, first_name), INDEX idx_employees_status (employment_status)
) ENGINE=InnoDB;
