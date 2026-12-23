-- VXC-243: Link verification evidence to the remediation that produced it.
ALTER TABLE verification_results
    ADD COLUMN remediation_id BIGINT NULL,
    ADD CONSTRAINT fk_verification_results_remediation
        FOREIGN KEY (remediation_id) REFERENCES remediations(id) ON DELETE SET NULL;

CREATE INDEX idx_verification_results_remediation ON verification_results (remediation_id);
