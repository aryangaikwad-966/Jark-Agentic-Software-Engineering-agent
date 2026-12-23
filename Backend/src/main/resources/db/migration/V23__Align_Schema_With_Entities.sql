-- Align schema with current JPA entities. These columns existed on the entities
-- but were never covered by a migration (previously papered over by
-- ddl-auto=update drift).

ALTER TABLE evidence
    ADD COLUMN confidence DOUBLE PRECISION NULL;

ALTER TABLE findings
    ADD COLUMN class_name VARCHAR(255) NULL,
    ADD COLUMN explanation TEXT NULL,
    ADD COLUMN file_path VARCHAR(500) NOT NULL DEFAULT '',
    ADD COLUMN issue_type VARCHAR(50) NOT NULL DEFAULT 'GENERAL',
    ADD COLUMN line_range VARCHAR(50) NULL,
    ADD COLUMN metadata JSON NULL,
    ADD COLUMN method_name VARCHAR(255) NULL,
    ADD COLUMN repository_id BIGINT NOT NULL,
    ADD COLUMN suggested_remediation TEXT NULL,
    ADD COLUMN validation_status VARCHAR(30) NOT NULL DEFAULT 'PENDING';

ALTER TABLE findings
    ADD CONSTRAINT fk_findings_repository
        FOREIGN KEY (repository_id) REFERENCES repositories(id);

ALTER TABLE plans
    ADD COLUMN affected_artifacts JSON NULL,
    ADD COLUMN affected_files JSON NULL,
    ADD COLUMN expected_behavior TEXT NULL,
    ADD COLUMN finding_id BIGINT NOT NULL,
    ADD COLUMN risk TEXT NULL,
    ADD COLUMN rollback_strategy TEXT NULL,
    ADD COLUMN root_cause TEXT NULL,
    ADD COLUMN scope_boundaries JSON NULL,
    ADD COLUMN transformation_strategy TEXT NULL,
    ADD COLUMN verification_strategy TEXT NULL;

ALTER TABLE plans
    ADD CONSTRAINT fk_plans_finding
        FOREIGN KEY (finding_id) REFERENCES findings(id);

ALTER TABLE verification_results
    ADD COLUMN diff_matches_plan BOOLEAN NULL,
    ADD COLUMN exit_code INT NULL,
    ADD COLUMN intended_files_modified BOOLEAN NULL,
    ADD COLUMN stderr TEXT NULL,
    ADD COLUMN stdout TEXT NULL,
    ADD COLUMN unexpected_modifications BOOLEAN NULL,
    ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
