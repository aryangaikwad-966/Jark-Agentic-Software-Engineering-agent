-- VerificationResult.execution is optional in the entity: the verification
-- row is persisted before the Execution record is linked, so the column must
-- be nullable.
ALTER TABLE verification_results
    ALTER COLUMN execution_id DROP NOT NULL;
