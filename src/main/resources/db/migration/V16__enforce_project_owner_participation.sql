-- The owning department is part of a project's effective participant set by definition.
-- project_departments stores only additional participants; owner_department_id is non-null
-- and has a foreign key to departments, so exactly one valid owner always exists.
ALTER TABLE projects
    ADD CONSTRAINT ck_projects_owner_department_required
    CHECK (owner_department_id IS NOT NULL);

-- Remove the trigger created by an earlier failed local migration attempt, if present.
DROP TRIGGER IF EXISTS trg_projects_add_owner_participant;
