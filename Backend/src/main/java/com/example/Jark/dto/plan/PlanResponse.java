package com.example.Jark.dto.plan;

import java.time.LocalDateTime;

import com.example.Jark.entity.Plan;

/** Approved-plan-safe projection; structured JSON fields remain JSON for the client to render safely. */
public record PlanResponse(
        Long id, Long findingId, Long investigationId, String title, String description, String rootCause,
        String affectedFiles, String proposedChanges, String risk, String verificationStrategy,
        String rollbackStrategy, String scopeBoundaries, String status, LocalDateTime createdAt) {
    public static PlanResponse from(Plan plan) {
        return new PlanResponse(plan.getId(), plan.getFinding().getId(), plan.getInvestigation().getId(), plan.getTitle(),
                plan.getDescription(), plan.getRootCause(), plan.getAffectedFiles(), plan.getProposedChanges(), plan.getRisk(),
                plan.getVerificationStrategy(), plan.getRollbackStrategy(), plan.getScopeBoundaries(), plan.getStatus(),
                plan.getCreatedAt());
    }
}
