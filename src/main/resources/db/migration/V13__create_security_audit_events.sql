CREATE TABLE security_audit_events (
 id BIGINT NOT NULL AUTO_INCREMENT,
 actor_account_id BIGINT NULL,
 subject_account_id BIGINT NULL,
 subject_employee_id BIGINT NULL,
 event_type VARCHAR(100) NOT NULL,
 details VARCHAR(500) NULL,
 occurred_at DATETIME NOT NULL,
 PRIMARY KEY(id),
 CONSTRAINT fk_security_audit_actor FOREIGN KEY(actor_account_id) REFERENCES user_accounts(id),
 CONSTRAINT fk_security_audit_subject_account FOREIGN KEY(subject_account_id) REFERENCES user_accounts(id),
 CONSTRAINT fk_security_audit_subject_employee FOREIGN KEY(subject_employee_id) REFERENCES employees(id),
 INDEX idx_security_audit_time(occurred_at),
 INDEX idx_security_audit_subject(subject_account_id,occurred_at),
 INDEX idx_security_audit_type(event_type,occurred_at)
) ENGINE=InnoDB;
