package com.example.Jark.evaluation.remediation;

import java.time.LocalDateTime;
import java.util.List;

/** Full remediation evaluation report: aggregate metrics plus per-case evidence. */
public record RemediationEvaluationReport(
        LocalDateTime generatedAt,
        RemediationEvaluationMetrics metrics,
        List<RemediationCaseResult> cases
) {
    public String toMarkdown() {
        StringBuilder sb = new StringBuilder();
        sb.append("# Remediation Evaluation Report\n\n");
        sb.append("Generated: ").append(generatedAt).append("\n\n");
        sb.append(metrics.toMarkdown()).append("\n");
        sb.append("## Case Detail\n\n");
        sb.append("| Remediation | Plan | Status | Verification | Repairs | Patch correct | Scope compliant |\n");
        sb.append("| --- | --- | --- | --- | --- | --- | --- |\n");
        for (RemediationCaseResult c : cases) {
            sb.append(String.format("| %d | %d | %s | %s | %s | %s | %s |%n",
                    c.remediationId(), c.planId(), c.remediationStatus(),
                    c.verificationStatus() == null ? "n/a" : c.verificationStatus(),
                    c.repairAttemptCount() == null ? "0" : c.repairAttemptCount(),
                    c.patchCorrect() ? "yes" : "no",
                    c.scopeCompliant() ? "yes" : "no"));
        }
        return sb.toString();
    }
}
