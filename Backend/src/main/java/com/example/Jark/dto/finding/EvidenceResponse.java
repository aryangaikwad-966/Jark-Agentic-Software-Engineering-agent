package com.example.Jark.dto.finding;

import com.example.Jark.entity.Evidence;

/** Verifiable evidence projection; raw repository content is intentionally not expanded. */
public record EvidenceResponse(
        Long id, String source, String type, String filePath, String lineRange,
        String className, String methodName, String annotationName, String content, Double confidence) {
    public static EvidenceResponse from(Evidence evidence) {
        return new EvidenceResponse(evidence.getId(), evidence.getEvidenceSource(), evidence.getEvidenceType(),
                evidence.getFilePath(), evidence.getLineRange(), evidence.getClassName(), evidence.getMethodName(),
                evidence.getAnnotationName(), evidence.getContent(), evidence.getConfidence());
    }
}
