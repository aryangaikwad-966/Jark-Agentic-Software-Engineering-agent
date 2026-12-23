UPDATE evidence
SET source = 'UNKNOWN'
WHERE source IS NULL OR btrim(source) = '';

ALTER TABLE evidence RENAME COLUMN source TO evidence_source;
ALTER TABLE evidence ALTER COLUMN evidence_source TYPE VARCHAR(50);
ALTER TABLE evidence ALTER COLUMN evidence_source SET NOT NULL;
ALTER TABLE evidence ALTER COLUMN confidence_score TYPE DOUBLE PRECISION;

ALTER TABLE evidence
    ADD COLUMN file_path VARCHAR(500) NULL,
    ADD COLUMN line_range VARCHAR(50) NULL,
    ADD COLUMN class_name VARCHAR(255) NULL,
    ADD COLUMN method_name VARCHAR(255) NULL,
    ADD COLUMN annotation_name VARCHAR(255) NULL;
