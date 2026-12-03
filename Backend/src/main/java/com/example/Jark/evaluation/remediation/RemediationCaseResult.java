package com.example.Jark.evaluation.remediation;

import java.time.LocalDateTime;

/** Per-remediation evaluation row for auditability of aggregate metrics. */
public record RemediationCaseResult(
        Long remediationId,
        Long planId,
        String remediationStatus,
        boolean withinScope,
        String verificationStatus,
        Integer repairAttemptCount,
        boolean patchCorrect,
        boolean scopeCompliant,
        LocalDateTime completedAt
) {
}
