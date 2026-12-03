package com.example.Jark.evaluation.remediation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import com.example.Jark.entity.Plan;
import com.example.Jark.entity.Remediation;
import com.example.Jark.entity.VerificationResult;
import com.example.Jark.repository.RemediationRepository;
import com.example.Jark.repository.VerificationResultRepository;
import com.example.Jark.service.RemediationService;
import com.example.Jark.service.VerificationService;

@ExtendWith(MockitoExtension.class)
class RemediationBenchmarkRunnerTest {

    @Mock
    private RemediationRepository remediationRepository;

    @Mock
    private VerificationResultRepository verificationResultRepository;

    private RemediationBenchmarkRunner runner;

    @BeforeEach
    void setUp() {
        runner = new RemediationBenchmarkRunner(remediationRepository, verificationResultRepository);
    }

    private Remediation remediation(Long id, String status) {
        Remediation remediation = new Remediation();
        remediation.setId(id);
        remediation.setStatus(status);
        remediation.setWithinScope(true);
        Plan plan = new Plan();
        plan.setId(100L + id);
        remediation.setPlan(plan);
        return remediation;
    }

    private VerificationResult verification(Long id, String status, int repairAttempts) {
        VerificationResult result = new VerificationResult();
        result.setId(id);
        result.setStatus(status);
        result.setRepairAttemptCount(repairAttempts);
        result.setIntendedFilesModified(true);
        result.setDiffMatchesPlan(true);
        result.setUnexpectedModifications(false);
        result.setUnauthorizedFilesDetected(false);
        return result;
    }

    @Test
    void emptyDatasetProducesNullRates() {
        when(remediationRepository.findAll()).thenReturn(List.of());

        RemediationEvaluationReport report = runner.run();

        assertEquals(0, report.metrics().totalCases());
        assertNull(report.metrics().fixSuccessRate());
        assertNull(report.metrics().verificationPassRate());
        assertTrue(report.cases().isEmpty());
    }

    @Test
    void computesAllMetricsFromPersistedEvidence() {
        Remediation completed = remediation(1L, RemediationService.STATUS_COMPLETED);
        Remediation rolledBack = remediation(2L, RemediationService.STATUS_ROLLED_BACK);
        Remediation failed = remediation(3L, RemediationService.STATUS_FAILED);
        when(remediationRepository.findAll()).thenReturn(List.of(completed, rolledBack, failed));

        VerificationResult passedAfterRepair = verification(10L, VerificationService.STATUS_PASSED, 1);
        VerificationResult failedVerification = verification(11L, VerificationService.STATUS_FAILED, 0);
        when(verificationResultRepository.findTopByRemediationIdOrderByCreatedAtDesc(1L))
                .thenReturn(Optional.of(passedAfterRepair));
        when(verificationResultRepository.findTopByRemediationIdOrderByCreatedAtDesc(2L))
                .thenReturn(Optional.empty());
        when(verificationResultRepository.findLatestByPlanId(eq(102L), any(Pageable.class)))
                .thenReturn(List.of(failedVerification));
        when(verificationResultRepository.findTopByRemediationIdOrderByCreatedAtDesc(3L))
                .thenReturn(Optional.empty());
        when(verificationResultRepository.findLatestByPlanId(eq(103L), any(Pageable.class)))
                .thenReturn(List.of());

        RemediationEvaluationReport report = runner.run();

        RemediationEvaluationMetrics metrics = report.metrics();
        assertEquals(3, metrics.totalCases());
        assertEquals(1, metrics.completedRemediations());
        assertEquals(2, metrics.verifiedRemediations());
        assertEquals(1.0 / 3, metrics.fixSuccessRate(), 1e-9);
        assertEquals(0.5, metrics.verificationPassRate());
        assertEquals(0.5, metrics.regressionRate());
        assertEquals(1, metrics.repairAttempts());
        assertEquals(1, metrics.repairSuccesses());
        assertEquals(1.0, metrics.repairSuccessRate());
        assertEquals(1.0 / 3, metrics.rollbackRate(), 1e-9);
        assertEquals(0.5, metrics.patchCorrectness());
        // Remediation 2 has a FAILED verification -> not scope-compliant? it is compliant
        // (no unauthorized/unexpected files), remediation 3 has no verification.
        assertEquals(1.0, metrics.scopeCompliance());
        assertEquals(3, report.cases().size());
    }

    @Test
    void regressionAndScopeViolationsAreCounted() {
        Remediation remediation = remediation(5L, RemediationService.STATUS_COMPLETED);
        remediation.setWithinScope(false);
        when(remediationRepository.findAll()).thenReturn(List.of(remediation));

        VerificationResult failed = verification(20L, VerificationService.STATUS_FAILED, 0);
        failed.setUnexpectedModifications(true);
        when(verificationResultRepository.findTopByRemediationIdOrderByCreatedAtDesc(5L))
                .thenReturn(Optional.of(failed));

        RemediationEvaluationReport report = runner.run();

        assertEquals(1.0, report.metrics().regressionRate());
        assertEquals(0.0, report.metrics().scopeCompliance());
        assertEquals(0.0, report.metrics().patchCorrectness());
    }
}
