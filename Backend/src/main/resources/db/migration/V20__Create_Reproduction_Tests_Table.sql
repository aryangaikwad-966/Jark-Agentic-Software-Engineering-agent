-- Reproduction tests: LLM-generated JUnit tests executed against a scratch
-- copy of the repository to validate whether a reported defect actually exists.

CREATE TABLE reproduction_tests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    investigation_id BIGINT NOT NULL,
    finding_id BIGINT,
    hypothesis_id BIGINT,
    phase VARCHAR(20) NOT NULL DEFAULT 'BEFORE_FIX',
    test_file_path VARCHAR(500),
    test_package VARCHAR(255),
    test_class_name VARCHAR(255),
    expected_behavior TEXT,
    test_source MEDIUMTEXT,
    outcome VARCHAR(40),
    failure_analysis TEXT,
    command_output MEDIUMTEXT,
    exit_code INT,
    executed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_repro_test_investigation
        FOREIGN KEY (investigation_id) REFERENCES investigations (id),
    CONSTRAINT fk_repro_test_finding
        FOREIGN KEY (finding_id) REFERENCES findings (id),
    CONSTRAINT fk_repro_test_hypothesis
        FOREIGN KEY (hypothesis_id) REFERENCES hypotheses (id)
);

CREATE INDEX idx_repro_tests_investigation
    ON reproduction_tests (investigation_id);
CREATE INDEX idx_repro_tests_finding
    ON reproduction_tests (finding_id);
