package com.example.Jark.dto.investigation;

import java.time.LocalDateTime;

import com.example.Jark.entity.ReproductionTest;

/**
 * API view of a generated reproduction test and its execution outcome.
 */
public record ReproductionTestResponse(
        Long id,
        Long investigationId,
        Long findingId,
        Long hypothesisId,
        String phase,
        String testFilePath,
        String testPackage,
        String testClassName,
        String expectedBehavior,
        String testSource,
        String outcome,
        String failureAnalysis,
        Integer exitCode,
        LocalDateTime executedAt,
        LocalDateTime createdAt
) {
    public static ReproductionTestResponse from(ReproductionTest t) {
        return new ReproductionTestResponse(
                t.getId(),
                t.getInvestigation() != null ? t.getInvestigation().getId() : null,
                t.getFinding() != null ? t.getFinding().getId() : null,
                t.getHypothesis() != null ? t.getHypothesis().getId() : null,
                t.getPhase(), t.getTestFilePath(), t.getTestPackage(), t.getTestClassName(),
                t.getExpectedBehavior(), t.getTestSource(), t.getOutcome(),
                t.getFailureAnalysis(), t.getExitCode(), t.getExecutedAt(), t.getCreatedAt());
    }
}
