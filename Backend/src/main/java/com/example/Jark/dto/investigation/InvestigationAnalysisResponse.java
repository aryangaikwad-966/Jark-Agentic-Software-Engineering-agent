package com.example.Jark.dto.investigation;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.example.Jark.entity.ChallengeResult;
import com.example.Jark.entity.Hypothesis;
import com.example.Jark.entity.HypothesisEvidence;
import com.example.Jark.entity.ModelExecution;

/**
 * Multi-LLM investigation analysis: hypotheses with cross-model challenge
 * results and per-model execution provenance.
 */
public record InvestigationAnalysisResponse(
        List<HypothesisView> hypotheses,
        List<ChallengeView> challenges,
        List<ModelExecutionView> modelExecutions
) {

    public record HypothesisView(
            Long id,
            String hypothesisKey,
            String originModelId,
            String originModelName,
            String status,
            Double confidence,
            Map<String, Object> diagnosis,
            List<Map<String, Object>> proposals,
            List<EvidenceView> evidence,
            LocalDateTime createdAt
    ) {
        public static HypothesisView from(Hypothesis h, List<HypothesisEvidence> evidence) {
            return new HypothesisView(h.getId(), h.getHypothesisKey(), h.getOriginModelId(),
                    h.getOriginModelName(), h.getStatus(), h.getConfidence(),
                    h.getDiagnosis(), h.getProposals(),
                    evidence == null ? List.of()
                            : evidence.stream().map(EvidenceView::from).toList(),
                    h.getCreatedAt());
        }
    }

    /** Deterministic evidence collected on a hypothesis's behalf during falsification. */
    public record EvidenceView(
            Long id,
            int challengeRound,
            String evidenceType,
            String source,
            String filePath,
            String lineRange,
            String content,
            LocalDateTime createdAt
    ) {
        public static EvidenceView from(HypothesisEvidence e) {
            return new EvidenceView(e.getId(), e.getChallengeRound(), e.getEvidenceType(),
                    e.getSource(), e.getFilePath(), e.getLineRange(), e.getContent(),
                    e.getCreatedAt());
        }
    }

    public record ChallengeView(
            Long id,
            Long hypothesisId,
            String reviewerModelId,
            String reviewerModelName,
            int round,
            String verdict,
            Map<String, Object> response,
            LocalDateTime createdAt
    ) {
        public static ChallengeView from(ChallengeResult c) {
            return new ChallengeView(c.getId(),
                    c.getHypothesis() != null ? c.getHypothesis().getId() : null,
                    c.getReviewerModelId(), c.getReviewerModelName(), c.getRound(),
                    c.getVerdict(), c.getResponse(), c.getCreatedAt());
        }
    }

    public record ModelExecutionView(
            Long id,
            String modelId,
            String provider,
            String modelName,
            String purpose,
            boolean success,
            Long latencyMs,
            int attempts,
            String error,
            LocalDateTime createdAt
    ) {
        public static ModelExecutionView from(ModelExecution e) {
            return new ModelExecutionView(e.getId(), e.getModelId(), e.getProvider(),
                    e.getModelName(), e.getPurpose(), e.isSuccess(), e.getLatencyMs(),
                    e.getAttempts(), e.getError(), e.getCreatedAt());
        }
    }
}
