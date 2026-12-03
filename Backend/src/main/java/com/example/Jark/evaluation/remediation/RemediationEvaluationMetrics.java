package com.example.Jark.evaluation.remediation;

/**
 * Aggregate remediation quality metrics, measured independently from investigation metrics.
 * Rates are {@code null} when their denominator is zero so reports never fabricate values.
 */
public record RemediationEvaluationMetrics(

    /** Remediation cases evaluated. */
    int totalCases,

    /** Remediations that reached COMPLETED status. */
    int completedRemediations,

    /** Remediations with at least one verification result. */
    int verifiedRemediations,

    /** Share of remediations that completed without failure (COMPLETED / total). */
    Double fixSuccessRate,

    /** Share of verified remediations whose latest verification PASSED. */
    Double verificationPassRate,

    /** Share of verified remediations whose latest verification FAILED (regressions introduced). */
    Double regressionRate,

    /** Total bounded repair attempts recorded across all verifications. */
    int repairAttempts,

    /** Repair attempts after which the latest verification PASSED. */
    int repairSuccesses,

    /** repairSuccesses / repairAttempts; null when no repair was attempted. */
    Double repairSuccessRate,

    /** Share of remediations that ended ROLLED_BACK. */
    Double rollbackRate,

    /**
     * Share of verified remediations whose patch was correct:
     * PASSED verification with matching diff and no unexpected modifications.
     */
    Double patchCorrectness,

    /**
     * Share of all remediations that stayed within approved scope:
     * withinScope flag set and no unauthorized/unexpected file modifications detected.
     */
    Double scopeCompliance
) {
    public static RemediationEvaluationMetrics empty() {
        return new RemediationEvaluationMetrics(0, 0, 0, null, null, null, 0, 0, null, null, null, null);
    }

    /** Renders the metrics as a markdown section for the evaluation report. */
    public String toMarkdown() {
        return String.format("""
                ## Remediation Metrics

                | Metric | Value |
                | --- | --- |
                | Cases evaluated | %d |
                | Completed remediations | %d |
                | Verified remediations | %d |
                | Fix success rate | %s |
                | Verification pass rate | %s |
                | Regression rate | %s |
                | Repair attempts | %d |
                | Repair successes | %d |
                | Repair success rate | %s |
                | Rollback rate | %s |
                | Patch correctness | %s |
                | Scope compliance | %s |
                """,
                totalCases, completedRemediations, verifiedRemediations,
                pct(fixSuccessRate), pct(verificationPassRate), pct(regressionRate),
                repairAttempts, repairSuccesses, pct(repairSuccessRate),
                pct(rollbackRate), pct(patchCorrectness), pct(scopeCompliance));
    }

    private static String pct(Double rate) {
        return rate == null ? "n/a" : String.format("%.2f%%", rate * 100);
    }
}
