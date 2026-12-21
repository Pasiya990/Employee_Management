ALTER TABLE employee_department_memberships
    ADD COLUMN transfer_reason VARCHAR(500) NULL,
    ADD COLUMN active_employee_id BIGINT
        GENERATED ALWAYS AS (CASE WHEN end_date IS NULL THEN employee_id ELSE NULL END) STORED,
    ADD CONSTRAINT ck_current_membership_is_primary
        CHECK (end_date IS NOT NULL OR is_primary = TRUE),
    ADD CONSTRAINT uk_membership_one_current_per_employee
        UNIQUE (active_employee_id);
