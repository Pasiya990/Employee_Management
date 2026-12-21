
ALTER TABLE security_audit_events
    ADD COLUMN resource_type VARCHAR(50) NULL AFTER event_type,
    ADD COLUMN resource_id BIGINT NULL AFTER resource_type;

CREATE INDEX idx_security_audit_resource
    ON security_audit_events(resource_type, resource_id, occurred_at);

CREATE INDEX idx_security_audit_actor_time
    ON security_audit_events(actor_account_id, occurred_at);
