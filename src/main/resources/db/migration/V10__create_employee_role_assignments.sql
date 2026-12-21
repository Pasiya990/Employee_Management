CREATE TABLE employee_role_assignments (
 id BIGINT NOT NULL AUTO_INCREMENT,
 employee_id BIGINT NOT NULL,
 role_id BIGINT NOT NULL,
 department_id BIGINT NULL,
 assigned_by BIGINT NULL,
 assigned_at DATETIME NOT NULL,
 start_date DATE NOT NULL,
 end_date DATE NULL,
 active_assignment_key VARCHAR(100) GENERATED ALWAYS AS
   (CASE WHEN end_date IS NULL THEN CONCAT(employee_id,':',role_id,':',COALESCE(department_id,0)) ELSE NULL END) STORED,
 PRIMARY KEY(id),
 CONSTRAINT fk_role_assignment_employee FOREIGN KEY(employee_id) REFERENCES employees(id),
 CONSTRAINT fk_role_assignment_role FOREIGN KEY(role_id) REFERENCES system_roles(id),
 CONSTRAINT fk_role_assignment_department FOREIGN KEY(department_id) REFERENCES departments(id),
 CONSTRAINT fk_role_assignment_assigner FOREIGN KEY(assigned_by) REFERENCES employees(id),
 CONSTRAINT ck_role_assignment_dates CHECK(end_date IS NULL OR end_date>=start_date),
 CONSTRAINT uk_active_employee_role_scope UNIQUE(active_assignment_key),
 INDEX idx_role_assignment_employee_dates(employee_id,start_date,end_date),
 INDEX idx_role_assignment_department(department_id)
) ENGINE=InnoDB;
