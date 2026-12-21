CREATE TABLE password_reset_tokens (
 id BIGINT NOT NULL AUTO_INCREMENT,
 user_account_id BIGINT NOT NULL,
 token_hash CHAR(64) NOT NULL,
 expires_at DATETIME NOT NULL,
 used_at DATETIME NULL,
 created_at DATETIME NOT NULL,
 PRIMARY KEY(id),
 CONSTRAINT fk_password_reset_account FOREIGN KEY(user_account_id) REFERENCES user_accounts(id),
 CONSTRAINT uk_password_reset_token_hash UNIQUE(token_hash),
 INDEX idx_password_reset_account_expiry(user_account_id,expires_at)
) ENGINE=InnoDB;
