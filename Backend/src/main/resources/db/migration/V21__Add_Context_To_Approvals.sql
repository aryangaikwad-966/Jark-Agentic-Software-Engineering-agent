ALTER TABLE approvals
    ADD COLUMN repository_context VARCHAR(500) NULL,
    ADD COLUMN workspace_context VARCHAR(500) NULL;
