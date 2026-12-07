package com.example.Jark.agent.llm.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Structured falsification verdict produced by an independent reviewer model
 * challenging one hypothesis. A reviewer may reject the hypothesis outright;
 * agreement between models is never treated as proof.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ChallengeVerdict(

        String hypothesisId,

        Verdict verdict,

        /** Arguments supporting the hypothesis. */
        List<String> supportingArguments,

        /** Repository evidence that contradicts the hypothesis. */
        List<String> contradictingEvidence,

        /** Claims in the hypothesis that lack supporting evidence. */
        List<String> unsupportedAssumptions,

        /** Evidence still needed before a decision is possible. */
        List<String> missingEvidence,

        /** Read-only investigation tools the reviewer asks Jark to run. */
        List<String> requestedTools,

        /** Tests or checks the reviewer asks Jark to run. */
        List<String> requestedTests,

        /** Alternative explanations more consistent with the code. */
        List<String> alternativeExplanations,

        /** Reviewer-reported confidence, 0.0–1.0. */
        double confidence
) {

    public enum Verdict {
        SUPPORTED,
        CHALLENGED,
        REJECTED,
        INSUFFICIENT_EVIDENCE,
        NEEDS_MORE_INVESTIGATION
    }
}
