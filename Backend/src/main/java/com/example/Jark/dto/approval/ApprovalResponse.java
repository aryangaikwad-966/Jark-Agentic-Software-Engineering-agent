package com.example.Jark.dto.approval;

import java.time.LocalDateTime;

import com.example.Jark.entity.Approval;
import com.fasterxml.jackson.annotation.JsonInclude;

/** API representation of an {@link Approval}; avoids leaking lazy JPA proxies. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApprovalResponse(
        Long id,
        Long planId,
        Long userId,
        String decision,
        String comments,
        LocalDateTime approvedAt,
        Boolean usedForRemediation
) {
    public static ApprovalResponse from(Approval approval) {
        return new ApprovalResponse(
                approval.getId(),
                approval.getPlan() != null ? approval.getPlan().getId() : null,
                approval.getUser() != null ? approval.getUser().getId() : null,
                approval.getDecision(),
                approval.getComments(),
                approval.getApprovedAt(),
                approval.getUsedForRemediation());
    }
}
