package com.example.Jark.dto.finding;

import java.time.LocalDateTime;

import com.example.Jark.entity.Finding;

/** Finding projection suitable for the browser; evidence has its own endpoint. */
public record FindingResponse(
        Long id, String issueType, String severity, String title, String description,
        String filePath, String lineRange, String validationStatus, String suggestedRemediation,
        LocalDateTime createdAt) {
    public static FindingResponse from(Finding finding) {
        String title = finding.getDescription();
        if (title != null && title.length() > 100) {
            title = title.substring(0, 97) + "...";
        }
        return new FindingResponse(finding.getId(), finding.getIssueType(), finding.getSeverity(), title,
                finding.getDescription(), finding.getFilePath(), finding.getLineRange(), finding.getValidationStatus(),
                finding.getSuggestedRemediation(), finding.getCreatedAt());
    }
}
