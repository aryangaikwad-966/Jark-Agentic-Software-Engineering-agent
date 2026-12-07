-- Links hypotheses to the concrete repository evidence collected on their behalf
-- during cross-model falsification (Phase 4 evidence provenance).

CREATE TABLE hypothesis_evidence (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    hypothesis_id BIGINT NOT NULL,
    challenge_round INT NOT NULL DEFAULT 0,
    evidence_type VARCHAR(50) NOT NULL,
    source VARCHAR(100),
    file_path VARCHAR(500),
    line_range VARCHAR(50),
    content TEXT,
    metadata JSON,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_hypothesis_evidence_hypothesis
        FOREIGN KEY (hypothesis_id) REFERENCES hypotheses (id)
);

CREATE INDEX idx_hypothesis_evidence_hypothesis
    ON hypothesis_evidence (hypothesis_id);
