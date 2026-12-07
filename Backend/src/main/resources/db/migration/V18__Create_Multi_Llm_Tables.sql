-- Multi-LLM investigation engine: model executions, hypotheses, challenges (VXC multi-model stage)

CREATE TABLE model_executions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    investigation_id BIGINT NOT NULL,
    model_id VARCHAR(100) NOT NULL,
    provider VARCHAR(50) NOT NULL,
    model_name VARCHAR(200) NOT NULL,
    purpose VARCHAR(30) NOT NULL,
    success BOOLEAN NOT NULL,
    latency_ms BIGINT,
    attempts INT NOT NULL DEFAULT 1,
    error TEXT,
    output MEDIUMTEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_model_exec_investigation FOREIGN KEY (investigation_id)
        REFERENCES investigations(id) ON DELETE CASCADE,
    INDEX idx_model_exec_investigation (investigation_id)
);

CREATE TABLE hypotheses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    investigation_id BIGINT NOT NULL,
    hypothesis_key VARCHAR(500) NOT NULL,
    origin_model_id VARCHAR(100) NOT NULL,
    origin_model_name VARCHAR(200) NOT NULL,
    diagnosis JSON,
    proposals JSON,
    status VARCHAR(40) NOT NULL DEFAULT 'PROPOSED',
    confidence DOUBLE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NULL,
    CONSTRAINT fk_hypothesis_investigation FOREIGN KEY (investigation_id)
        REFERENCES investigations(id) ON DELETE CASCADE,
    INDEX idx_hypotheses_investigation (investigation_id)
);

CREATE TABLE challenge_results (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    hypothesis_id BIGINT NOT NULL,
    reviewer_model_id VARCHAR(100) NOT NULL,
    reviewer_model_name VARCHAR(200) NOT NULL,
    round INT NOT NULL,
    verdict VARCHAR(40) NOT NULL,
    response JSON,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_challenge_hypothesis FOREIGN KEY (hypothesis_id)
        REFERENCES hypotheses(id) ON DELETE CASCADE,
    INDEX idx_challenge_hypothesis (hypothesis_id)
);
