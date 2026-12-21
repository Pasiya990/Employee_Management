-- Some databases applied an earlier V17 task_assignees definition with a
-- composite primary key and no surrogate id. Preserve all rows while bringing
-- that shape in line with the current JPA entity. Fresh databases already have
-- the id primary key, so both steps are no-ops there.
SET @task_assignee_has_id = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'task_assignees' AND column_name = 'id'
);
SET @task_assignee_add_id = IF(
    @task_assignee_has_id = 0,
    'ALTER TABLE task_assignees ADD COLUMN id BIGINT NOT NULL AUTO_INCREMENT, ADD UNIQUE INDEX uk_task_assignee_surrogate_id (id)',
    'SELECT 1'
);
PREPARE task_assignee_add_id_stmt FROM @task_assignee_add_id;
EXECUTE task_assignee_add_id_stmt;
DEALLOCATE PREPARE task_assignee_add_id_stmt;

SET @task_assignee_id_is_primary = (
    SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'task_assignees'
      AND index_name = 'PRIMARY' AND column_name = 'id'
);
SET @task_assignee_promote_id = IF(
    @task_assignee_id_is_primary = 0,
    'ALTER TABLE task_assignees DROP PRIMARY KEY, DROP INDEX uk_task_assignee_surrogate_id, ADD PRIMARY KEY (id), ADD UNIQUE INDEX uk_task_assignee (task_id, employee_id)',
    'SELECT 1'
);
PREPARE task_assignee_promote_id_stmt FROM @task_assignee_promote_id;
EXECUTE task_assignee_promote_id_stmt;
DEALLOCATE PREPARE task_assignee_promote_id_stmt;
