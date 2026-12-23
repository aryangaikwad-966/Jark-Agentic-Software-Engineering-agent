-- Drop legacy findings columns that no entity maps. They were created by V5
-- before the Finding entity schema settled, and `title` being NOT NULL without
-- a default made every insert fail.
ALTER TABLE findings
    DROP COLUMN title,
    DROP COLUMN category,
    DROP COLUMN affected_files,
    DROP COLUMN evidence_data,
    DROP COLUMN status;
