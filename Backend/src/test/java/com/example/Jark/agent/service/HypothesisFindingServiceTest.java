package com.example.Jark.agent.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.Jark.agent.dto.RequestClassification;
import com.example.Jark.entity.CodeRepository;
import com.example.Jark.entity.Finding;
import com.example.Jark.entity.Hypothesis;
import com.example.Jark.entity.HypothesisEvidence;
import com.example.Jark.entity.Investigation;
import com.example.Jark.evidence.model.EvidenceItem;
import com.example.Jark.evidence.model.StructuredFinding;
import com.example.Jark.evidence.service.EvidenceEngine;
import com.example.Jark.repository.AgentTraceRepository;
import com.example.Jark.repository.FindingRepository;
import com.example.Jark.repository.HypothesisEvidenceRepository;
import com.example.Jark.service.InvestigationEventService;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Finding Agent tests: SUPPORTED hypotheses become candidate findings only
 * after their claimed repository location is verified through read-only tools.
 */
@ExtendWith(MockitoExtension.class)
class HypothesisFindingServiceTest {

    @Mock private InvestigationToolExecutor toolExecutor;
    @Mock private HypothesisEvidenceRepository hypothesisEvidenceRepository;
    @Mock private FindingRepository findingRepository;
    @Mock private EvidenceEngine evidenceEngine;
    @Mock private AgentTraceRepository agentTraceRepository;
    @Mock private InvestigationEventService investigationEventService;

    private HypothesisFindingService service;
    private Investigation investigation;

    @BeforeEach
    void setUp() {
        service = new HypothesisFindingService(toolExecutor, hypothesisEvidenceRepository,
                findingRepository, evidenceEngine, agentTraceRepository,
                investigationEventService, new ObjectMapper());
        CodeRepository repo = new CodeRepository();
        repo.setId(7L);
        repo.setName("demo");
        investigation = new Investigation();
        investigation.setId(42L);
        investigation.setRepository(repo);
    }

    private Hypothesis supportedHypothesis() {
        Hypothesis h = new Hypothesis();
        h.setId(9L);
        h.setInvestigation(investigation);
        h.setHypothesisKey("missing auth|usercontrollerjava");
        h.setOriginModelId("model-a");
        h.setOriginModelName("llama3.1");
        h.setStatus(Hypothesis.STATUS_SUPPORTED);
        h.setConfidence(0.9);
        h.setDiagnosis(Map.of(
                "rootCause", "deleteUser lacks authorization check",
                "filesAndSymbols", List.of("src/main/java/com/example/UserController.java#deleteUser")));
        return h;
    }

    private void stubVerifiedReadFile() throws Exception {
        when(toolExecutor.execute(eq(7L), eq("readFile"), anyString()))
                .thenReturn("{\"success\":true,\"content\":\"class UserController {}\",\"filePath\":\"x\"}");
    }

    private void stubFindingPersistence() {
        when(findingRepository.findByInvestigationId(42L)).thenReturn(List.of());
        when(hypothesisEvidenceRepository.findByHypothesisIdOrderByCreatedAtAsc(9L)).thenReturn(List.of());
        when(evidenceEngine.recordFinding(eq(investigation), any(StructuredFinding.class)))
                .thenAnswer(inv -> {
                    Finding f = new Finding();
                    f.setId(100L);
                    f.setFilePath("src/main/java/com/example/UserController.java");
                    return f;
                });
        when(agentTraceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void supportedHypothesisWithVerifiedLocationProducesFinding() throws Exception {
        stubVerifiedReadFile();
        stubFindingPersistence();

        List<Finding> findings = service.recordFindings(investigation,
                List.of(supportedHypothesis()), List.of(), RequestClassification.INVESTIGATE_AND_REMEDIATE);

        assertEquals(1, findings.size());
        ArgumentCaptor<StructuredFinding> captor = ArgumentCaptor.forClass(StructuredFinding.class);
        verify(evidenceEngine).recordFinding(eq(investigation), captor.capture());
        StructuredFinding sf = captor.getValue();
        assertEquals("src/main/java/com/example/UserController.java", sf.filePath());
        assertEquals("UserController", sf.targetClass());
        assertEquals("deleteUser", sf.targetMethod());
        assertEquals("PENDING_VALIDATION", sf.validationStatus());
        assertTrue(sf.evidenceReferences().stream().anyMatch(e -> "MULTI_LLM_VERIFICATION".equals(e.source())));
        assertTrue(sf.evidenceReferences().stream().anyMatch(e -> "HYPOTHESIS".equals(e.evidenceType())));
    }

    @Test
    void rejectedHypothesisNeverProducesFinding() throws Exception {
        Hypothesis h = supportedHypothesis();
        h.setStatus(Hypothesis.STATUS_REJECTED);

        List<Finding> findings = service.recordFindings(investigation, List.of(h), List.of(), null);

        assertTrue(findings.isEmpty());
        verify(evidenceEngine, never()).recordFinding(any(), any());
        verify(toolExecutor, never()).execute(anyLong(), anyString(), anyString());
    }

    @Test
    void unverifiedLocationIsRejected() throws Exception {
        when(toolExecutor.execute(eq(7L), eq("readFile"), anyString()))
                .thenReturn("{\"success\":false,\"message\":\"File not found or not accessible\"}");
        when(findingRepository.findByInvestigationId(42L)).thenReturn(List.of());
        when(agentTraceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        List<Finding> findings = service.recordFindings(investigation,
                List.of(supportedHypothesis()), List.of(), null);

        assertTrue(findings.isEmpty());
        verify(evidenceEngine, never()).recordFinding(any(), any());
    }

    @Test
    void hypothesisWithoutVerifiableLocationIsRejected() throws Exception {
        Hypothesis h = supportedHypothesis();
        h.setDiagnosis(Map.of("rootCause", "vague claim", "filesAndSymbols", List.of("some prose")));
        when(findingRepository.findByInvestigationId(42L)).thenReturn(List.of());
        when(agentTraceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        List<Finding> findings = service.recordFindings(investigation, List.of(h), List.of(), null);

        assertTrue(findings.isEmpty());
        verify(toolExecutor, never()).execute(anyLong(), anyString(), anyString());
    }

    @Test
    void alreadyClaimedFilePathIsSkipped() throws Exception {
        Finding existing = new Finding();
        existing.setFilePath("src/main/java/com/example/UserController.java");
        when(findingRepository.findByInvestigationId(42L)).thenReturn(List.of(existing));
        when(agentTraceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        List<Finding> findings = service.recordFindings(investigation,
                List.of(supportedHypothesis()), List.of(), null);

        assertTrue(findings.isEmpty());
        verify(toolExecutor, never()).execute(anyLong(), anyString(), anyString());
    }

    @Test
    void reviewerEvidenceIsAttachedToFinding() throws Exception {
        stubVerifiedReadFile();
        stubFindingPersistence();
        HypothesisEvidence link = new HypothesisEvidence();
        link.setChallengeRound(1);
        link.setSource("findMethod");
        link.setContent("deleteUser method signature verified");
        when(hypothesisEvidenceRepository.findByHypothesisIdOrderByCreatedAtAsc(9L))
                .thenReturn(List.of(link));

        service.recordFindings(investigation, List.of(supportedHypothesis()), List.of(), null);

        ArgumentCaptor<StructuredFinding> captor = ArgumentCaptor.forClass(StructuredFinding.class);
        verify(evidenceEngine).recordFinding(eq(investigation), captor.capture());
        List<EvidenceItem> refs = captor.getValue().evidenceReferences();
        assertTrue(refs.stream().anyMatch(e -> "TOOL_CALL".equals(e.evidenceType())
                && "findMethod".equals(e.source())));
    }

    @Test
    void classOnlySymbolUsesFindClassVerification() throws Exception {
        Hypothesis h = supportedHypothesis();
        h.setDiagnosis(Map.of("rootCause", "missing check", "filesAndSymbols",
                List.of("com.example.UserController")));
        when(toolExecutor.execute(eq(7L), eq("findClass"), anyString()))
                .thenReturn("{\"success\":true,\"message\":\"Class found successfully\"}");
        when(findingRepository.findByInvestigationId(42L)).thenReturn(List.of());
        when(hypothesisEvidenceRepository.findByHypothesisIdOrderByCreatedAtAsc(9L)).thenReturn(List.of());
        when(evidenceEngine.recordFinding(eq(investigation), any(StructuredFinding.class)))
                .thenReturn(new Finding());
        when(agentTraceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        List<Finding> findings = service.recordFindings(investigation, List.of(h), List.of(), null);

        assertEquals(1, findings.size());
        verify(toolExecutor).execute(eq(7L), eq("findClass"), anyString());
    }
}
