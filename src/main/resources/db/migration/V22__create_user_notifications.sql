
CREATE TABLE user_notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_account_id BIGINT NOT NULL,
    notification_type VARCHAR(60) NOT NULL,
    title VARCHAR(150) NOT NULL,
    message VARCHAR(500) NOT NULL,
    resource_type VARCHAR(50) NULL,
    resource_id BIGINT NULL,
    created_at DATETIME NOT NULL,
    read_at DATETIME NULL,

    PRIMARY KEY (id),

    CONSTRAINT fk_user_notifications_recipient
        FOREIGN KEY (recipient_account_id)
        REFERENCES user_accounts(id),

    CONSTRAINT ck_user_notifications_resource
        CHECK (
            (resource_type IS NULL AND resource_id IS NULL)
            OR
            (resource_type IS NOT NULL AND resource_id IS NOT NULL)
        ),

    INDEX idx_notifications_recipient_created
        (recipient_account_id, created_at, id),

    INDEX idx_notifications_recipient_read
        (recipient_account_id, read_at, created_at)
) ENGINE=InnoDB;
