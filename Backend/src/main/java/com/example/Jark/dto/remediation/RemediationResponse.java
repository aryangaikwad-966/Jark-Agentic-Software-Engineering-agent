package com.example.Jark.dto.remediation;

import java.time.LocalDateTime;

import com.example.Jark.entity.Remediation;

/** Safe remediation status and diff projection for the execution workspace. */
public record RemediationResponse(
        Long id, Long planId, String strategy, String status, String diff, String modifiedFiles,
        Boolean withinScope, String errorMessage, String rollbackInfo, LocalDateTime startedAt, LocalDateTime completedAt) {
    public static RemediationResponse from(Remediation remediation) {
        return new RemediationResponse(remediation.getId(), remediation.getPlan().getId(),
                remediation.getTransformationStrategy(), remediation.getStatus(), remediation.getDiff(),
                remediation.getModifiedFiles(), remediation.getWithinScope(), remediation.getErrorMessage(),
                remediation.getRollbackInfo(), remediation.getStartedAt(), remediation.getCompletedAt());
    }
}
