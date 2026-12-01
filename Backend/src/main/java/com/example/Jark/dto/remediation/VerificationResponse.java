package com.example.Jark.dto.remediation;

import com.example.Jark.entity.VerificationResult;

/** The seven verification gates exposed as evidence, never inferred client-side. */
public record VerificationResponse(Long id, String status, Boolean intendedFilesModified,
        Boolean unauthorizedFilesDetected, Boolean diffMatchesPlan, String buildStatus, String testStatus,
        String staticAnalysisStatus, Boolean unexpectedModifications, Integer repairAttemptCount,
        String verificationLog) {
    public static VerificationResponse from(VerificationResult result) {
        return new VerificationResponse(result.getId(), result.getStatus(), result.getIntendedFilesModified(),
                result.getUnauthorizedFilesDetected(), result.getDiffMatchesPlan(), result.getBuildStatus(),
                result.getTestStatus(), result.getStaticAnalysisStatus(), result.getUnexpectedModifications(),
                result.getRepairAttemptCount(), result.getVerificationLog());
    }
}
