package com.example.Jark.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Jark.entity.Execution;
import com.example.Jark.entity.Remediation;
import com.example.Jark.entity.VerificationResult;
import com.example.Jark.repository.ExecutionRepository;
import com.example.Jark.repository.VerificationResultRepository;
import com.example.Jark.service.reproduction.ReproductionTestService;

/** Runs a completed remediation in the sandbox and attaches auditable verification evidence. */
@Service
public class RemediationExecutionService {
    private final ExecutionSandboxService sandboxService;
    private final VerificationService verificationService;
    private final ExecutionRepository executionRepository;
    private final VerificationResultRepository verificationResultRepository;
    private final ExecutionEventService executionEventService;
    private final ReproductionTestService reproductionTestService;

    public RemediationExecutionService(ExecutionSandboxService sandboxService, VerificationService verificationService,
            ExecutionRepository executionRepository, VerificationResultRepository verificationResultRepository,
            ExecutionEventService executionEventService,
            ReproductionTestService reproductionTestService) {
        this.sandboxService = sandboxService;
        this.verificationService = verificationService;
        this.executionRepository = executionRepository;
        this.verificationResultRepository = verificationResultRepository;
        this.executionEventService = executionEventService;
        this.reproductionTestService = reproductionTestService;
    }

    @Transactional
    public VerificationResult verify(Remediation remediation) {
        executionEventService.publishRemediationStatus(remediation, "VERIFYING");
        String containerId = null;
        try {
            containerId = sandboxService.spinUpContainer(remediation.getWorkspacePath(), "jark-remediation-" + remediation.getId());
            Execution execution = new Execution();
            execution.setPlan(remediation.getPlan());
            execution.setDockerContainerId(containerId);
            execution.setStatus("RUNNING");
            execution = executionRepository.save(execution);
            executionEventService.publishRemediationStatus(remediation, "EXECUTION_RUNNING");

            VerificationResult result = verificationService.verifyRemediation(remediation.getId(), containerId,
                    remediation.getWorkspacePath());
            result.setExecution(execution);
            result = verificationResultRepository.save(result);
            execution.setStatus("PASSED".equals(result.getStatus()) ? "COMPLETED" : "FAILED");
            execution.setExecutionLog(result.getVerificationLog());
            executionRepository.save(execution);
            executionEventService.publishVerification(result);
            executionEventService.publishRemediationStatus(remediation, "VERIFICATION_" + result.getStatus());

            // Re-run any reproduction tests generated during investigation against
            // the post-remediation workspace. Failures here never change the
            // verification verdict — they are recorded as AFTER_FIX evidence.
            if (VerificationService.STATUS_PASSED.equals(result.getStatus())) {
                try {
                    reproductionTestService.rerunAfterRemediation(remediation);
                } catch (Exception e) {
                    executionEventService.publishRemediationError(remediation,
                            "Reproduction re-run failed: " + e.getMessage());
                }
            }
            return result;
        } catch (RuntimeException exception) {
            executionEventService.publishRemediationError(remediation, exception.getMessage());
            throw exception;
        } finally {
            if (containerId != null) {
                sandboxService.destroyContainer(containerId);
            }
        }
    }
}
