package com.example.Jark.evaluation.remediation;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Jark.entity.Remediation;
import com.example.Jark.entity.VerificationResult;
import com.example.Jark.repository.RemediationRepository;
import com.example.Jark.repository.VerificationResultRepository;
import com.example.Jark.service.RemediationService;
import com.example.Jark.service.VerificationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Computes remediation quality metrics independently from investigation metrics.
 * All rates are derived from persisted Remediation and VerificationResult rows,
 * so the report reflects real execution evidence rather than placeholders.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class RemediationBenchmarkRunner {

    private final RemediationRepository remediationRepository;
    private final VerificationResultRepository verificationResultRepository;

    /** Evaluates every remediation in the system. */
    @Transactional(readOnly = true)
    public RemediationEvaluationReport run() {
        return evaluate(remediationRepository.findAll());
    }

    /** Evaluates remediations belonging to a single repository. */
    @Transactional(readOnly = true)
    public RemediationEvaluationReport runForRepository(Long repositoryId) {
        List<Remediation> scoped = remediationRepository.findAll().stream()
                .filter(remediation -> remediation.getPlan() != null
                        && remediation.getPlan().getInvestigation() != null
                        && remediation.getPlan().getInvestigation().getRepository() != null
                        && repositoryId.equals(remediation.getPlan().getInvestigation().getRepository().getId()))
                .toList();
        return evaluate(scoped);
    }

    private RemediationEvaluationReport evaluate(List<Remediation> remediations) {
        log.info("Evaluating {} remediation cases", remediations.size());

        List<RemediationCaseResult> cases = new ArrayList<>();
        int completed = 0;
        int verified = 0;
        int passed = 0;
        int failed = 0;
        int correctPatches = 0;
        int compliant = 0;
        int repairAttempts = 0;
        int repairSuccesses = 0;
        int rolledBack = 0;

        for (Remediation remediation : remediations) {
            Optional<VerificationResult> latest = latestVerification(remediation);
            VerificationResult verification = latest.orElse(null);

            boolean isCompleted = RemediationService.STATUS_COMPLETED.equals(remediation.getStatus());
            boolean isRolledBack = RemediationService.STATUS_ROLLED_BACK.equals(remediation.getStatus());
            boolean verificationPassed = verification != null
                    && VerificationService.STATUS_PASSED.equals(verification.getStatus());
            boolean verificationFailed = verification != null
                    && "FAILED".equals(verification.getStatus());
            boolean patchCorrect = verificationPassed
                    && Boolean.TRUE.equals(verification.getDiffMatchesPlan())
                    && Boolean.TRUE.equals(verification.getIntendedFilesModified())
                    && !Boolean.TRUE.equals(verification.getUnexpectedModifications());
            boolean scopeCompliant = Boolean.TRUE.equals(remediation.getWithinScope())
                    && (verification == null
                            || (!Boolean.TRUE.equals(verification.getUnauthorizedFilesDetected())
                                    && !Boolean.TRUE.equals(verification.getUnexpectedModifications())));

            if (isCompleted) {
                completed++;
            }
            if (isRolledBack) {
                rolledBack++;
            }
            if (verification != null) {
                verified++;
                if (verificationPassed) {
                    passed++;
                }
                if (verificationFailed) {
                    failed++;
                }
                if (patchCorrect) {
                    correctPatches++;
                }
                int attempts = verification.getRepairAttemptCount() == null ? 0 : verification.getRepairAttemptCount();
                repairAttempts += attempts;
                if (verificationPassed && attempts > 0) {
                    repairSuccesses++;
                }
            }
            if (scopeCompliant) {
                compliant++;
            }

            cases.add(new RemediationCaseResult(
                    remediation.getId(),
                    remediation.getPlan() == null ? null : remediation.getPlan().getId(),
                    remediation.getStatus(),
                    Boolean.TRUE.equals(remediation.getWithinScope()),
                    verification == null ? null : verification.getStatus(),
                    verification == null ? null : verification.getRepairAttemptCount(),
                    patchCorrect,
                    scopeCompliant,
                    remediation.getCompletedAt()));
        }

        int total = remediations.size();
        RemediationEvaluationMetrics metrics = new RemediationEvaluationMetrics(
                total,
                completed,
                verified,
                rate(completed, total),
                rate(passed, verified),
                rate(failed, verified),
                repairAttempts,
                repairSuccesses,
                rate(repairSuccesses, repairAttempts),
                rate(rolledBack, total),
                rate(correctPatches, verified),
                rate(compliant, total));

        RemediationEvaluationReport report = new RemediationEvaluationReport(
                LocalDateTime.now(), metrics, cases);
        log.info("Remediation evaluation completed:\n{}", report.toMarkdown());
        return report;
    }

    private Optional<VerificationResult> latestVerification(Remediation remediation) {
        Optional<VerificationResult> byRemediation = verificationResultRepository
                .findTopByRemediationIdOrderByCreatedAtDesc(remediation.getId());
        if (byRemediation.isPresent() || remediation.getPlan() == null) {
            return byRemediation;
        }
        return verificationResultRepository
                .findLatestByPlanId(remediation.getPlan().getId(), PageRequest.of(0, 1))
                .stream().findFirst();
    }

    private static Double rate(int numerator, int denominator) {
        return denominator == 0 ? null : (double) numerator / denominator;
    }
}
