package com.example.Jark.dto.investigation;

import java.time.LocalDateTime;

import com.example.Jark.entity.Investigation;

/** Safe investigation summary; it intentionally excludes hidden model reasoning. */
public record InvestigationResponse(
        Long id,
        Long repositoryId,
        String title,
        String status,
        LocalDateTime startedAt,
        LocalDateTime completedAt) {
    public static InvestigationResponse from(Investigation investigation) {
        return new InvestigationResponse(
                investigation.getId(),
                investigation.getRepository().getId(),
                investigation.getTitle(),
                investigation.getStatus(),
                investigation.getStartedAt(),
                investigation.getCompletedAt());
    }
}
