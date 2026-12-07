package com.example.Jark.agent.llm.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Structured root-cause hypothesis produced independently by one model.
 * Parsed from validated JSON output — never from free prose.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ModelDiagnosis(

        /** Client-supplied hypothesis identifier, unique within one response. */
        String hypothesisId,

        /** Root-cause hypothesis statement. */
        String rootCause,

        /** Technical explanation of why this is the likely cause. */
        String explanation,

        /** Relevant files and symbols (paths, class/method names). */
        List<String> filesAndSymbols,

        /** Evidence the hypothesis requires to be considered proven. */
        List<String> requiredEvidence,

        /** Evidence already present in the investigation context. */
        List<String> availableEvidence,

        /** Evidence that is missing and must be collected. */
        List<String> missingEvidence,

        /** Suggested reproduction strategy, if one exists. */
        String reproductionStrategy,

        /** Potential remediation direction (not a patch). */
        String remediationDirection,

        /** Model-reported confidence, 0.0–1.0. Never treated as proof. */
        double confidence,

        /** Assumptions the hypothesis depends on. */
        List<String> assumptions,

        /** Risks or caveats of acting on this hypothesis. */
        List<String> risks
) {
}
