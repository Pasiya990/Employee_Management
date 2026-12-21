CREATE TABLE login_attempts (
 id BIGINT NOT NULL AUTO_INCREMENT,
 email_key CHAR(64) NOT NULL,
 failed_attempts INT NOT NULL DEFAULT 0,
 window_started_at DATETIME NOT NULL,
 locked_until DATETIME NULL,
 updated_at DATETIME NOT NULL,
 PRIMARY KEY(id),
 CONSTRAINT uk_login_attempt_email_key UNIQUE(email_key),
 CONSTRAINT ck_login_attempt_nonnegative CHECK(failed_attempts>=0)
) ENGINE=InnoDB;
