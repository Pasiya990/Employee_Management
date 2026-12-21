CREATE TABLE employee_department_memberships (
 id BIGINT NOT NULL AUTO_INCREMENT,
 employee_id BIGINT NOT NULL,
 department_id BIGINT NOT NULL,
 start_date DATE NOT NULL,
 end_date DATE,
 is_primary BOOLEAN NOT NULL DEFAULT TRUE,
 created_at DATETIME NOT NULL,
 PRIMARY KEY (id),
 CONSTRAINT fk_membership_employee FOREIGN KEY(employee_id) REFERENCES employees(id),
 CONSTRAINT fk_membership_department FOREIGN KEY(department_id) REFERENCES departments(id),
 CONSTRAINT ck_membership_dates CHECK (end_date IS NULL OR end_date >= start_date),
 INDEX idx_membership_employee_dates (employee_id, start_date, end_date), INDEX idx_membership_department (department_id)
) ENGINE=InnoDB;
