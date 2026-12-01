package com.example.Jark.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Jark.entity.Execution;
import com.example.Jark.entity.Remediation;
import com.example.Jark.entity.VerificationResult;
import com.example.Jark.repository.ExecutionRepository;
import com.example.Jark.repository.VerificationResultRepository;

/** Runs a completed remediation in the sandbox and attaches auditable verification evidence. */
@Service
public class RemediationExecutionService {
    private final ExecutionSandboxService sandboxService;
    private final VerificationService verificationService;
    private final ExecutionRepository executionRepository;
    private final VerificationResultRepository verificationResultRepository;

    public RemediationExecutionService(ExecutionSandboxService sandboxService, VerificationService verificationService,
            ExecutionRepository executionRepository, VerificationResultRepository verificationResultRepository) {
        this.sandboxService = sandboxService;
        this.verificationService = verificationService;
        this.executionRepository = executionRepository;
        this.verificationResultRepository = verificationResultRepository;
    }

    @Transactional
    public VerificationResult verify(Remediation remediation) {
        String containerId = sandboxService.spinUpContainer(remediation.getWorkspacePath(), "jark-remediation-" + remediation.getId());
        Execution execution = new Execution();
        execution.setPlan(remediation.getPlan());
        execution.setDockerContainerId(containerId);
        execution.setStatus("RUNNING");
        execution = executionRepository.save(execution);
        try {
            VerificationResult result = verificationService.verifyRemediation(remediation.getId(), containerId,
                    remediation.getWorkspacePath());
            result.setExecution(execution);
            verificationResultRepository.save(result);
            execution.setStatus("PASSED".equals(result.getStatus()) ? "COMPLETED" : "FAILED");
            execution.setExecutionLog(result.getVerificationLog());
            executionRepository.save(execution);
            return result;
        } finally {
            sandboxService.destroyContainer(containerId);
        }
    }
}
