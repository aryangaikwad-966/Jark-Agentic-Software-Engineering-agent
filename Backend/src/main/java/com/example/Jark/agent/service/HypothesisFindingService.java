package com.example.Jark.agent.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Jark.agent.dto.RequestClassification;
import com.example.Jark.dto.investigation.AgentTraceResponse;
import com.example.Jark.entity.AgentTrace;
import com.example.Jark.entity.Finding;
import com.example.Jark.entity.Hypothesis;
import com.example.Jark.entity.HypothesisEvidence;
import com.example.Jark.entity.Investigation;
import com.example.Jark.evidence.model.EvidenceItem;
import com.example.Jark.evidence.model.LineRange;
import com.example.Jark.evidence.model.StructuredFinding;
import com.example.Jark.evidence.service.EvidenceEngine;
import com.example.Jark.repository.AgentTraceRepository;
import com.example.Jark.repository.FindingRepository;
import com.example.Jark.repository.HypothesisEvidenceRepository;
import com.example.Jark.service.InvestigationEventService;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Finding Agent: converts hypotheses that survived cross-model falsification
 * (SUPPORTED) into candidate findings. A SUPPORTED verdict alone never creates
 * a finding — the claimed repository location must first be verified through
 * the same read-only investigation tools, and the resulting finding still has
 * to pass {@link com.example.Jark.validator.FindingValidator} before it can be
 * CONFIRMED. Unsupported or unverifiable hypotheses are rejected with traces.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HypothesisFindingService {

    private final InvestigationToolExecutor toolExecutor;
    private final HypothesisEvidenceRepository hypothesisEvidenceRepository;
    private final FindingRepository findingRepository;
    private final EvidenceEngine evidenceEngine;
    private final AgentTraceRepository agentTraceRepository;
    private final InvestigationEventService investigationEventService;
    private final ObjectMapper objectMapper;

    @Transactional
    /**
     * Converts hypotheses that survived cross-model falsification (SUPPORTED)
     * into candidate findings. This is the Finding Agent role: a SUPPORTED
     * verdict alone never creates a finding — the claimed repository location
     * must first be verified through the same read-only investigation tools,
     * and the resulting finding still has to pass {@link FindingValidator}
     * before it can be CONFIRMED.
     */
    public List<Finding> recordFindings(Investigation investigation, List<Hypothesis> hypotheses,
                                                     List<EvidenceItem> collectedEvidence, RequestClassification classification) {
        if (hypotheses == null || hypotheses.isEmpty()) {
            return List.of();
        }
        Long repoId = investigation.getRepository().getId();
        Set<String> claimedPaths = new HashSet<>(findingRepository.findByInvestigationId(investigation.getId())
                .stream().map(Finding::getFilePath).filter(java.util.Objects::nonNull).toList());

        List<Finding> produced = new ArrayList<>();
        int attempted = 0;
        for (Hypothesis hypothesis : hypotheses) {
            if (attempted >= 3 || produced.size() + claimedPaths.size() >= 4) {
                break;
            }
            if (!Hypothesis.STATUS_SUPPORTED.equals(hypothesis.getStatus())) {
                continue;
            }
            attempted++;
            try {
                Finding finding = recordFindingFromHypothesis(investigation, hypothesis,
                        collectedEvidence, classification, claimedPaths, repoId);
                if (finding != null) {
                    produced.add(finding);
                    if (finding.getFilePath() != null) {
                        claimedPaths.add(finding.getFilePath());
                    }
                }
            } catch (Exception e) {
                log.error("Failed to convert hypothesis {} to finding", hypothesis.getId(), e);
                persistTrace(investigation, "FAILURE", "Hypothesis-to-finding conversion error",
                        Map.of("hypothesisId", String.valueOf(hypothesis.getId())),
                        Map.of("error", String.valueOf(e.getMessage())));
            }
        }
        return produced;
    }

    /**
     * Builds a StructuredFinding for one SUPPORTED hypothesis after verifying
     * its claimed location against the repository. Returns null (with a trace)
     * when the hypothesis cannot be grounded in verifiable repository evidence.
     */
    private Finding recordFindingFromHypothesis(Investigation investigation, Hypothesis hypothesis,
                                              List<EvidenceItem> collectedEvidence, RequestClassification classification,
                                              Set<String> claimedPaths, Long repoId) {
        Map<String, Object> diagnosis = hypothesis.getDiagnosis() != null ? hypothesis.getDiagnosis() : Map.of();
        String rootCause = stringValue(diagnosis.get("rootCause"));
        List<String> symbols = stringList(diagnosis.get("filesAndSymbols"));

        // Derive the claimed repository location from model output — this is a
        // claim to verify, not a fact.
        String filePath = null;
        String targetClass = null;
        String targetMethod = null;
        for (String entry : symbols) {
            String symbol = entry.trim();
            if (symbol.isEmpty()) {
                continue;
            }
            String pathPart = symbol.contains("#") ? symbol.substring(0, symbol.indexOf('#')) : symbol;
            String methodPart = symbol.contains("#") ? symbol.substring(symbol.indexOf('#') + 1) : null;
            if (pathPart.toLowerCase().endsWith(".java")) {
                if (filePath == null) {
                    filePath = pathPart;
                }
                if (targetMethod == null && methodPart != null && !methodPart.isBlank()) {
                    targetMethod = methodPart.split("\\(")[0];
                }
            } else if (targetClass == null && pathPart.matches(".*\\.[A-Z][A-Za-z0-9_]*")) {
                targetClass = pathPart.substring(pathPart.lastIndexOf('.') + 1);
            }
        }
        if (filePath == null && targetClass == null) {
            persistTrace(investigation, "DECISION", "Hypothesis rejected: no verifiable repository location",
                    Map.of("hypothesisKey", String.valueOf(hypothesis.getHypothesisKey())), null);
            return null;
        }
        if (filePath != null && claimedPaths.contains(filePath)) {
            persistTrace(investigation, "DECISION", "Hypothesis skipped: location already covered by another finding",
                    Map.of("hypothesisKey", String.valueOf(hypothesis.getHypothesisKey()), "filePath", filePath), null);
            return null;
        }
        if (targetClass == null && filePath != null) {
            String fileName = filePath.substring(filePath.lastIndexOf('/') + 1).replace(".java", "");
            targetClass = fileName;
        }

        // Evidence Agent step: verify the claimed location exists through the
        // same read-only tools the investigator uses. Model claims alone are
        // never sufficient.
        String verificationJson;
        try {
            if (filePath != null) {
                verificationJson = toolExecutor.execute(repoId, "readFile",
                        objectMapper.writeValueAsString(Map.of("filePath", filePath)));
            } else {
                verificationJson = toolExecutor.execute(repoId, "findClass",
                        objectMapper.writeValueAsString(Map.of("className", targetClass)));
            }
        } catch (Exception e) {
            persistTrace(investigation, "DECISION", "Hypothesis rejected: location verification failed",
                    Map.of("hypothesisKey", String.valueOf(hypothesis.getHypothesisKey()), "filePath",
                            String.valueOf(filePath), "className", String.valueOf(targetClass)),
                    Map.of("error", String.valueOf(e.getMessage())));
            return null;
        }
        boolean locationVerified = verificationJson != null
                && verificationJson.contains("\"success\":true");
        if (!locationVerified) {
            persistTrace(investigation, "DECISION", "Hypothesis rejected: claimed location not found in repository",
                    Map.of("hypothesisKey", String.valueOf(hypothesis.getHypothesisKey()), "filePath",
                            String.valueOf(filePath), "className", String.valueOf(targetClass)), null);
            return null;
        }

        // Assemble verifiable evidence: the tool-verified location plus the
        // reviewer-collected hypothesis evidence, never raw model prose alone.
        List<EvidenceItem> refs = new ArrayList<>();
        String verifiedSnippet = verificationJson.length() > 2000
                ? verificationJson.substring(0, 2000) : verificationJson;
        refs.add(EvidenceItem.fileContent("MULTI_LLM_VERIFICATION", verifiedSnippet,
                filePath != null ? filePath : "", LineRange.of(1, 1)));
        for (HypothesisEvidence link : hypothesisEvidenceRepository.findByHypothesisIdOrderByCreatedAtAsc(hypothesis.getId())) {
            Map<String, Object> meta = new java.util.HashMap<>();
            meta.put("hypothesisKey", hypothesis.getHypothesisKey());
            meta.put("challengeRound", link.getChallengeRound());
            refs.add(new EvidenceItem("TOOL_CALL", link.getSource() != null ? link.getSource() : "reviewer",
                    link.getContent() != null && !link.getContent().isBlank()
                            ? link.getContent().substring(0, Math.min(link.getContent().length(), 2000))
                            : "Reviewer-collected evidence",
                    meta, 0.8));
        }
        Map<String, Object> provenance = new java.util.HashMap<>();
        provenance.put("hypothesisKey", hypothesis.getHypothesisKey());
        provenance.put("originModelId", hypothesis.getOriginModelId());
        provenance.put("originModelName", hypothesis.getOriginModelName());
        provenance.put("confidence", hypothesis.getConfidence());
        refs.add(new EvidenceItem("HYPOTHESIS", "MultiModelInvestigation",
                rootCause != null ? rootCause : "Validated hypothesis " + hypothesis.getHypothesisKey(),
                provenance, hypothesis.getConfidence() != null ? hypothesis.getConfidence() : 0.5));

        String description = rootCause != null ? rootCause : "Issue identified by multi-model investigation";
        String title = description.length() > 80 ? description.substring(0, 77) + "..." : description;
        String issueType = com.example.Jark.evidence.model.IssueTypes.fromText(description);

        StructuredFinding structuredFinding = StructuredFinding.builder()
                .repositoryId(repoId)
                .filePath(filePath != null ? filePath : "src/main/java/" + targetClass + ".java")
                .lineRange(LineRange.of(1, 1))
                .targetClass(targetClass)
                .targetMethod(targetMethod)
                .issueType(issueType)
                .severity(severityFromConfidence(hypothesis.getConfidence()))
                .title(title)
                .description(description + " [validated hypothesis " + hypothesis.getHypothesisKey() + "]")
                .evidenceReferences(refs)
                .evidenceSource("HYBRID")
                .validationStatus("PENDING_VALIDATION")
                .build();

        Finding finding = evidenceEngine.recordFinding(investigation, structuredFinding);
        persistTrace(investigation, "FINDING", "Candidate finding from validated hypothesis",
                Map.of("hypothesisKey", String.valueOf(hypothesis.getHypothesisKey()),
                        "originModel", String.valueOf(hypothesis.getOriginModelName())),
                Map.of("findingId", String.valueOf(finding.getId()), "filePath", String.valueOf(finding.getFilePath())));
        return finding;
    }

    private String severityFromConfidence(Double confidence) {
        if (confidence == null) {
            return "MEDIUM";
        }
        if (confidence >= 0.75) {
            return "HIGH";
        }
        if (confidence >= 0.5) {
            return "MEDIUM";
        }
        return "LOW";
    }

    private String stringValue(Object value) {
        return value instanceof String s && !s.isBlank() ? s : null;
    }

    @SuppressWarnings("unchecked")
    private List<String> stringList(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }


    private void persistTrace(Investigation investigation, String stepType, String description,
                              Map<String, Object> input, Map<String, Object> output) {
        try {
            AgentTrace trace = new AgentTrace();
            trace.setInvestigation(investigation);
            trace.setStepType(stepType);
            trace.setStepDescription(description);
            trace.setInputData(input != null ? objectMapper.writeValueAsString(input) : null);
            trace.setOutputData(output != null ? objectMapper.writeValueAsString(output) : null);
            AgentTrace persisted = agentTraceRepository.save(trace);
            investigationEventService.publishTrace(
                    investigation.getRepository().getId(), AgentTraceResponse.from(persisted));
        } catch (Exception e) {
            log.error("Failed to persist hypothesis-finding trace", e);
        }
    }
}
