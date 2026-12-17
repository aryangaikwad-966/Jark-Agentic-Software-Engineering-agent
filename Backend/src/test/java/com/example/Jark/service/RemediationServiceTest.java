package com.example.Jark.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.Jark.entity.Approval;
import com.example.Jark.entity.Plan;
import com.example.Jark.entity.Remediation;
import com.example.Jark.repository.PlanRepository;
import com.example.Jark.repository.RemediationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RemediationServiceTest {

    private Remediation remediation;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        remediation = new Remediation();
        remediation.setId(1L);
        remediation.setStatus(RemediationService.STATUS_IN_PROGRESS);
        remediation.setWithinScope(true);
    }

    @Test
    void testRemediationIsValidForVerification() {
        remediation.setStatus(RemediationService.STATUS_COMPLETED);
        remediation.setWithinScope(true);

        assertTrue(remediation.isValidForVerification());
    }

    @Test
    void testRemediationIsNotValidForVerification_NotCompleted() {
        remediation.setStatus(RemediationService.STATUS_IN_PROGRESS);
        remediation.setWithinScope(true);

        assertFalse(remediation.isValidForVerification());
    }

    @Test
    void testRemediationIsNotValidForVerification_NotWithinScope() {
        remediation.setStatus(RemediationService.STATUS_COMPLETED);
        remediation.setWithinScope(false);

        assertFalse(remediation.isValidForVerification());
    }

    @Test
    void testRemediationMarkCompleted() {
        String diff = "Sample diff";
        String modifiedFiles = "[\"file1.java\"]";

        remediation.markCompleted(diff, modifiedFiles);

        assertEquals(RemediationService.STATUS_COMPLETED, remediation.getStatus());
        assertEquals(diff, remediation.getDiff());
        assertEquals(modifiedFiles, remediation.getModifiedFiles());
        assertNotNull(remediation.getCompletedAt());
    }

    @Test
    void testRemediationMarkFailed() {
        String errorMessage = "Transformation failed";

        remediation.markFailed(errorMessage);

        assertEquals(RemediationService.STATUS_FAILED, remediation.getStatus());
        assertEquals(errorMessage, remediation.getErrorMessage());
        assertNotNull(remediation.getCompletedAt());
    }

    @Test
    void testRemediationMarkRolledBack() {
        String rollbackInfo = "Rollback via git";

        remediation.markRolledBack(rollbackInfo);

        assertEquals(RemediationService.STATUS_ROLLED_BACK, remediation.getStatus());
        assertEquals(rollbackInfo, remediation.getRollbackInfo());
        assertNotNull(remediation.getCompletedAt());
    }

    @Test
    void testTransformationStrategyConstants() {
        assertEquals("AST", RemediationService.STRATEGY_AST);
        assertEquals("OPENREWRITE", RemediationService.STRATEGY_OPENREWRITE);
        assertEquals("AI_PATCH", RemediationService.STRATEGY_AI_PATCH);
    }

    @Test
    void testStatusConstants() {
        assertEquals("IN_PROGRESS", RemediationService.STATUS_IN_PROGRESS);
        assertEquals("COMPLETED", RemediationService.STATUS_COMPLETED);
        assertEquals("FAILED", RemediationService.STATUS_FAILED);
        assertEquals("ROLLED_BACK", RemediationService.STATUS_ROLLED_BACK);
    }

    @Test
    void applyRemediationRejectsPlanPathOutsideWorkspaceBeforeWriting() throws Exception {
        Path workspace = Files.createDirectory(tempDir.resolve("workspace"));
        Path outsideDirectory = Files.createDirectory(tempDir.resolve("outside"));
        Path outsideFile = outsideDirectory.resolve("Target.java");
        String originalContent = "package com.example; class Target { void serviceMethod() {} }";
        Files.writeString(outsideFile, originalContent);

        Plan plan = new Plan();
        plan.setId(7L);
        plan.setAffectedFiles("[\"../outside/Target.java\"]");
        plan.setProposedChanges("""
                {"operations":[{"type":"ADD_METHOD_ANNOTATION","method":"serviceMethod","annotation":"Transactional"}]}
                """);

        ApprovalService approvalService = mock(ApprovalService.class);
        PlanRepository planRepository = mock(PlanRepository.class);
        RemediationRepository remediationRepository = mock(RemediationRepository.class);
        RollbackService rollbackService = mock(RollbackService.class);
        MetricsService metricsService = mock(MetricsService.class);
        ExecutionEventService executionEventService = mock(ExecutionEventService.class);
        AstAnalysisService astAnalysisService = mock(AstAnalysisService.class);

        when(approvalService.verifyApprovalForRemediation(7L, null, workspace.toString()))
                .thenReturn(new Approval());
        when(planRepository.findById(7L)).thenReturn(Optional.of(plan));
        when(remediationRepository.save(any(Remediation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RemediationService service = new RemediationService(
                remediationRepository,
                planRepository,
                approvalService,
                astAnalysisService,
                new ObjectMapper(),
                rollbackService,
                metricsService,
                executionEventService);

        assertThrows(IllegalStateException.class,
                () -> service.applyRemediation(7L, null, workspace.toString()));
        assertEquals(originalContent, Files.readString(outsideFile));
    }
}
