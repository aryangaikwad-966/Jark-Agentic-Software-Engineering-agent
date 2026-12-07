package com.example.Jark.service.reproduction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

import com.example.Jark.dto.investigation.AgentTraceResponse;
import com.example.Jark.entity.AgentTrace;
import com.example.Jark.entity.CodeRepository;
import com.example.Jark.entity.Finding;
import com.example.Jark.entity.Investigation;
import com.example.Jark.entity.Plan;
import com.example.Jark.entity.Remediation;
import com.example.Jark.entity.ReproductionTest;
import com.example.Jark.evidence.service.EvidenceEngine;
import com.example.Jark.repository.AgentTraceRepository;
import com.example.Jark.repository.HypothesisRepository;
import com.example.Jark.repository.ReproductionTestRepository;
import com.example.Jark.service.ExecutionSandboxService;
import com.example.Jark.service.InvestigationEventService;
import com.fasterxml.jackson.databind.ObjectMapper;

class ReproductionTestServiceTest {

    @TempDir
    Path workspace;

    private ReproductionTestRepository reproductionTestRepository;
    private HypothesisRepository hypothesisRepository;
    private ExecutionSandboxService sandboxService;
    private EvidenceEngine evidenceEngine;
    private AgentTraceRepository traceRepository;
    private InvestigationEventService eventService;
    private ReproductionTestService service;

    private Investigation investigation;
    private Finding finding;

    private static final String VALID_SPEC_JSON = """
            {"testFilePath":"src/test/java/com/example/DeleteUserReproTest.java",
             "testPackage":"com.example",
             "testClassName":"DeleteUserReproTest",
             "expectedBehavior":"deleteUser returns 403 for non-admin users",
             "testSource":"package com.example;\\nimport org.junit.jupiter.api.Test;\\nimport static org.junit.jupiter.api.Assertions.assertEquals;\\nclass DeleteUserReproTest {\\n    @Test\\n    void nonAdminCannotDelete() {\\n        assertEquals(403, status);\\n    }\\n}\\n"}
            """;

    @BeforeEach
    void setUp() throws Exception {
        reproductionTestRepository = mock(ReproductionTestRepository.class);
        hypothesisRepository = mock(HypothesisRepository.class);
        sandboxService = mock(ExecutionSandboxService.class);
        evidenceEngine = mock(EvidenceEngine.class);
        traceRepository = mock(AgentTraceRepository.class);
        eventService = mock(InvestigationEventService.class);

        when(reproductionTestRepository.save(any())).thenAnswer(inv -> {
            ReproductionTest t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(99L);
            }
            return t;
        });
        when(hypothesisRepository.findByInvestigationIdOrderByCreatedAtAsc(any()))
                .thenReturn(List.of());
        when(traceRepository.save(any())).thenAnswer(inv -> {
            AgentTrace t = inv.getArgument(0);
            t.setId(1L);
            return t;
        });
        when(sandboxService.isDockerAvailable()).thenReturn(true);
        when(sandboxService.spinUpContainer(any(), any())).thenReturn("container-1");

        CodeRepository repo = new CodeRepository();
        repo.setId(7L);
        repo.setLocalPath(workspace.toString());
        investigation = new Investigation();
        investigation.setId(42L);
        investigation.setRepository(repo);
        investigation.setDescription("deleteUser missing authorization");

        finding = new Finding();
        finding.setId(5L);
        finding.setInvestigation(investigation);
        finding.setFilePath("src/main/java/com/example/UserController.java");
        finding.setClassName("UserController");
        finding.setMethodName("deleteUser");
        finding.setIssueType("SECURITY");
        finding.setDescription("deleteUser has no authorization check");

        // Original repo state: a source file, no test tree.
        Path src = workspace.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("UserController.java"),
                "package com.example; public class UserController { public void deleteUser() {} }");
    }

    private void useLlmResponse(String json) {
        ChatModel model = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                return new ChatResponse(List.of(new Generation(json)));
            }

            @Override
            public ChatOptions getDefaultOptions() {
                return null;
            }
        };
        service = new ReproductionTestService(ChatClient.builder(model).build(),
                reproductionTestRepository, hypothesisRepository, sandboxService,
                evidenceEngine, traceRepository, eventService, new ObjectMapper());
    }

    private void mockSandboxResult(int exitCode, String output) {
        when(sandboxService.executeCommandWithResult(any(), any(String[].class)))
                .thenReturn(new ExecutionSandboxService.CommandResult(exitCode, output));
    }

    // ── Outcome: DEFECT_REPRODUCED ──────────────────────────────────────────

    @Test
    void validTestExposingDefectIsReproduced() {
        useLlmResponse(VALID_SPEC_JSON);
        mockSandboxResult(1, """
                [INFO] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0
                [ERROR] DeleteUserReproTest.nonAdminCannotDelete <<< FAILURE!
                org.opentest4j.AssertionFailedError: expected: <403> but was: <200>
                """);

        ReproductionTest result = service.generateAndExecute(investigation, finding, "bug report");

        assertEquals(ReproductionTest.OUTCOME_REPRODUCED, result.getOutcome());
        assertEquals("DeleteUserReproTest", result.getTestClassName());
        assertEquals(1, result.getExitCode());
        assertNotNull(result.getTestSource());
        verify(evidenceEngine).attachEvidence(any(), any());
        // Original repository untouched: no src/test tree may exist in the workspace.
        assertTrue(!Files.exists(workspace.resolve("src/test")));
    }

    // ── Outcome: DEFECT_NOT_REPRODUCED ──────────────────────────────────────

    @Test
    void passingTestMeansDefectNotReproduced() {
        useLlmResponse(VALID_SPEC_JSON);
        mockSandboxResult(0, """
                [INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
                [INFO] BUILD SUCCESS
                """);

        ReproductionTest result = service.generateAndExecute(investigation, finding, "bug report");

        assertEquals(ReproductionTest.OUTCOME_NOT_REPRODUCED, result.getOutcome());
    }

    // ── Outcome: TEST_INVALID ───────────────────────────────────────────────

    @Test
    void invalidGeneratedTestIsRejectedBeforeExecution() {
        String evil = VALID_SPEC_JSON.replace("assertEquals(403, status);",
                "assertEquals(403, status); System.exit(0);");
        useLlmResponse(evil);

        ReproductionTest result = service.generateAndExecute(investigation, finding, "bug report");

        assertEquals(ReproductionTest.OUTCOME_INVALID, result.getOutcome());
        assertTrue(result.getFailureAnalysis().contains("validation"));
        verify(sandboxService, never()).spinUpContainer(any(), any());
    }

    @Test
    void compilationFailureIsTestInvalid() {
        useLlmResponse(VALID_SPEC_JSON);
        mockSandboxResult(1, """
                [ERROR] COMPILATION ERROR
                [ERROR] cannot find symbol: class Missing
                [INFO] BUILD FAILURE
                """);

        ReproductionTest result = service.generateAndExecute(investigation, finding, "bug report");

        assertEquals(ReproductionTest.OUTCOME_INVALID, result.getOutcome());
    }

    @Test
    void unrelatedTestErrorIsNotTreatedAsReproduction() {
        useLlmResponse(VALID_SPEC_JSON);
        mockSandboxResult(1, """
                [INFO] Tests run: 1, Failures: 0, Errors: 1, Skipped: 0
                [ERROR] DeleteUserReproTest.nonAdminCannotDelete <<< ERROR!
                java.lang.NullPointerException: Cannot invoke method on null
                """);

        ReproductionTest result = service.generateAndExecute(investigation, finding, "bug report");

        assertEquals(ReproductionTest.OUTCOME_INVALID, result.getOutcome());
    }

    // ── Outcome: TEST_EXECUTION_BLOCKED / INSUFFICIENT_EVIDENCE ─────────────

    @Test
    void missingDockerIsBlocked() {
        when(sandboxService.isDockerAvailable()).thenReturn(false);
        useLlmResponse(VALID_SPEC_JSON);

        ReproductionTest result = service.generateAndExecute(investigation, finding, "bug report");

        assertEquals(ReproductionTest.OUTCOME_BLOCKED, result.getOutcome());
        verify(sandboxService, never()).spinUpContainer(any(), any());
    }

    @Test
    void missingWorkspaceIsInsufficientEvidence() {
        investigation.getRepository().setLocalPath(null);
        useLlmResponse(VALID_SPEC_JSON);

        ReproductionTest result = service.generateAndExecute(investigation, finding, "bug report");

        assertEquals(ReproductionTest.OUTCOME_INSUFFICIENT, result.getOutcome());
    }

    // ── AFTER_FIX re-run ────────────────────────────────────────────────────

    @Test
    void sameTestRerunsAfterRemediation() {
        useLlmResponse(VALID_SPEC_JSON);
        mockSandboxResult(0, """
                [INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
                [INFO] BUILD SUCCESS
                """);

        ReproductionTest before = service.generateAndExecute(investigation, finding, "bug report");
        assertEquals(ReproductionTest.OUTCOME_NOT_REPRODUCED, before.getOutcome());

        // Seed the BEFORE_FIX record as the repository would return it.
        when(reproductionTestRepository
                .findByInvestigationIdAndPhaseOrderByCreatedAtAsc(42L, "BEFORE_FIX"))
                .thenReturn(List.of(before));

        Plan plan = new Plan();
        plan.setInvestigation(investigation);
        Remediation remediation = new Remediation();
        remediation.setPlan(plan);
        remediation.setWorkspacePath(workspace.toString());

        List<ReproductionTest> reruns = service.rerunAfterRemediation(remediation);

        assertEquals(1, reruns.size());
        ReproductionTest after = reruns.get(0);
        assertEquals(ReproductionTest.PHASE_AFTER_FIX, after.getPhase());
        assertEquals(before.getTestSource(), after.getTestSource());
        assertEquals(ReproductionTest.OUTCOME_NOT_REPRODUCED, after.getOutcome());
        // Two sandbox executions total: before-fix + after-fix.
        verify(sandboxService, org.mockito.Mockito.times(2))
                .executeCommandWithResult(any(), any(String[].class));
    }

    // ── Preservation ────────────────────────────────────────────────────────

    @Test
    void generatedTestNeverWrittenToOriginalWorkspace() throws Exception {
        useLlmResponse(VALID_SPEC_JSON);
        mockSandboxResult(1, """
                [INFO] Tests run: 1, Failures: 1, Errors: 0
                [ERROR] DeleteUserReproTest <<< FAILURE!
                org.opentest4j.AssertionFailedError: boom
                """);

        service.generateAndExecute(investigation, finding, "bug report");

        // Original workspace must contain only what it started with.
        assertTrue(Files.exists(workspace.resolve("src/main/java/com/example/UserController.java")));
        assertTrue(!Files.exists(workspace.resolve("src/test")));
        // Scratch dirs are cleaned up.
        assertEquals(0, Files.list(Path.of(System.getProperty("java.io.tmpdir")))
                .filter(p -> p.getFileName().toString().startsWith("jark-repro-"))
                .count());
    }
}
