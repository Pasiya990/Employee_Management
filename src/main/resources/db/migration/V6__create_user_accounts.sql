CREATE TABLE user_accounts (
 id BIGINT NOT NULL AUTO_INCREMENT,
 employee_id BIGINT NOT NULL,
 email VARCHAR(255) NOT NULL,
 password_hash VARCHAR(255) NOT NULL,
 account_status VARCHAR(30) NOT NULL,
 last_login_at DATETIME NULL,
 password_changed_at DATETIME NULL,
 created_at DATETIME NOT NULL,
 updated_at DATETIME NOT NULL,
 PRIMARY KEY (id),
 CONSTRAINT fk_user_account_employee FOREIGN KEY(employee_id) REFERENCES employees(id),
 CONSTRAINT uk_user_account_employee UNIQUE(employee_id),
 CONSTRAINT uk_user_account_email UNIQUE(email),
 CONSTRAINT ck_user_account_status CHECK(account_status IN ('ACTIVE','DISABLED','LOCKED','PENDING_ACTIVATION')),
 INDEX idx_user_accounts_status (account_status)
) ENGINE=InnoDB;
