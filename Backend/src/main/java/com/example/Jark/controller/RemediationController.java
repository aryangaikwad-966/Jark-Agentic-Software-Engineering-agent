package com.example.Jark.controller;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.Jark.dto.ApiResponse;
import com.example.Jark.dto.remediation.RemediationResponse;
import com.example.Jark.dto.remediation.VerificationResponse;
import com.example.Jark.entity.CodeRepository;
import com.example.Jark.entity.Plan;
import com.example.Jark.entity.Remediation;
import com.example.Jark.entity.VerificationResult;
import com.example.Jark.exception.ResourceNotFoundException;
import com.example.Jark.repository.PlanRepository;
import com.example.Jark.repository.RemediationRepository;
import com.example.Jark.repository.VerificationResultRepository;
import com.example.Jark.security.AuthenticatedUser;
import com.example.Jark.service.ExecutionEventService;
import com.example.Jark.service.RemediationExecutionService;
import com.example.Jark.service.RemediationService;
import com.example.Jark.service.RepairLoopService;
import com.example.Jark.service.RepositoryAccessService;

/** Starts and reads remediation only for an explicitly approved, owned plan. */
@RestController
@RequestMapping("/api/v1/repositories/{repositoryId}/plans/{planId}/remediations")
public class RemediationController {
    private final PlanRepository planRepository;
    private final RemediationRepository remediationRepository;
    private final RemediationService remediationService;
    private final RepositoryAccessService repositoryAccessService;
    private final RemediationExecutionService remediationExecutionService;
    private final RepairLoopService repairLoopService;
    private final ExecutionEventService executionEventService;
    private final VerificationResultRepository verificationResultRepository;

    public RemediationController(PlanRepository planRepository, RemediationRepository remediationRepository,
            RemediationService remediationService, RepositoryAccessService repositoryAccessService,
            RemediationExecutionService remediationExecutionService, RepairLoopService repairLoopService,
            ExecutionEventService executionEventService,
            VerificationResultRepository verificationResultRepository) {
        this.planRepository = planRepository;
        this.remediationRepository = remediationRepository;
        this.remediationService = remediationService;
        this.repositoryAccessService = repositoryAccessService;
        this.remediationExecutionService = remediationExecutionService;
        this.repairLoopService = repairLoopService;
        this.executionEventService = executionEventService;
        this.verificationResultRepository = verificationResultRepository;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<RemediationResponse>>> list(
            @PathVariable Long repositoryId, @PathVariable Long planId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requireOwnedPlan(repositoryId, planId, authenticatedUser);
        List<RemediationResponse> remediations = remediationRepository.findByPlanId(planId).stream()
                .map(RemediationResponse::from).toList();
        return ResponseEntity.ok(ApiResponse.success(remediations));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RemediationResponse>> start(
            @PathVariable Long repositoryId, @PathVariable Long planId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        CodeRepository repository = repositoryAccessService.requireOwnedRepository(repositoryId, authenticatedUser);
        requireOwnedPlan(repositoryId, planId, authenticatedUser);
        if (!"READY".equals(repository.getStatus()) || repository.getLocalPath() == null || repository.getLocalPath().isBlank()) {
            throw new IllegalStateException("Repository workspace is not ready for isolated remediation");
        }
        var remediation = remediationService.applyRemediation(planId, null, repository.getLocalPath());
        if ("COMPLETED".equals(remediation.getStatus())) {
            remediationExecutionService.verify(remediation);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Remediation completed; inspect its diff and verification before accepting it.",
                RemediationResponse.from(remediation)));
    }

    @GetMapping("/{remediationId}/verification")
    public ResponseEntity<ApiResponse<VerificationResponse>> verification(
            @PathVariable Long repositoryId, @PathVariable Long planId, @PathVariable Long remediationId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requireOwnedPlan(repositoryId, planId, authenticatedUser);
        Remediation remediation = requireOwnedRemediation(planId, remediationId);
        VerificationResult result = latestVerification(remediation)
                .orElseThrow(() -> new ResourceNotFoundException("Verification result", remediation.getId()));
        return ResponseEntity.ok(ApiResponse.success(VerificationResponse.from(result)));
    }

    @PostMapping("/{remediationId}/verification/{verificationId}/repair")
    public ResponseEntity<ApiResponse<VerificationResponse>> repair(
            @PathVariable Long repositoryId, @PathVariable Long planId, @PathVariable Long remediationId,
            @PathVariable Long verificationId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requireOwnedPlan(repositoryId, planId, authenticatedUser);
        Remediation remediation = requireOwnedRemediation(planId, remediationId);
        VerificationResult requested = verificationResultRepository.findById(verificationId)
                .filter(result -> belongsToRemediationOrPlan(result, remediation, planId))
                .orElseThrow(() -> new ResourceNotFoundException("Verification result", verificationId));

        executionEventService.publishRemediationStatus(remediation, "REPAIR_STARTED");
        String outcome = repairLoopService.attemptRepair(requested.getId());
        Remediation updatedRemediation = remediationRepository.findById(remediationId)
                .orElseThrow(() -> new ResourceNotFoundException("Remediation", remediationId));
        VerificationResult latest = latestVerification(updatedRemediation).orElse(requested);
        executionEventService.publishVerification(latest);
        executionEventService.publishRemediation(updatedRemediation);
        executionEventService.publishRemediationStatus(updatedRemediation, "REPAIR_" + outcome);
        return ResponseEntity.ok(ApiResponse.success("Bounded repair attempt completed", VerificationResponse.from(latest)));
    }

    @PostMapping("/{remediationId}/rollback")
    public ResponseEntity<ApiResponse<RemediationResponse>> rollback(
            @PathVariable Long repositoryId, @PathVariable Long planId, @PathVariable Long remediationId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requireOwnedPlan(repositoryId, planId, authenticatedUser);
        requireOwnedRemediation(planId, remediationId);
        return ResponseEntity.ok(ApiResponse.success("Rollback completed",
                RemediationResponse.from(remediationService.rollbackRemediation(remediationId))));
    }

    private Plan requireOwnedPlan(Long repositoryId, Long planId, AuthenticatedUser authenticatedUser) {
        repositoryAccessService.requireOwnedRepository(repositoryId, authenticatedUser);
        return planRepository.findById(planId)
                .filter(plan -> plan.getFinding() != null && plan.getFinding().getRepository() != null
                        && repositoryId.equals(plan.getFinding().getRepository().getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Plan", planId));
    }

    private Remediation requireOwnedRemediation(Long planId, Long remediationId) {
        return remediationRepository.findById(remediationId)
                .filter(item -> planId.equals(item.getPlan().getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Remediation", remediationId));
    }

    private Optional<VerificationResult> latestVerification(Remediation remediation) {
        return verificationResultRepository.findTopByRemediationIdOrderByCreatedAtDesc(remediation.getId())
                .or(() -> verificationResultRepository.findAll().stream()
                        .filter(item -> item.getExecution() != null
                                && remediation.getPlan().getId().equals(item.getExecution().getPlan().getId()))
                        .max(Comparator.comparing(VerificationResult::getCreatedAt)));
    }

    private boolean belongsToRemediationOrPlan(VerificationResult result, Remediation remediation, Long planId) {
        if (result.getRemediation() != null) {
            return remediation.getId().equals(result.getRemediation().getId());
        }
        return result.getExecution() != null && result.getExecution().getPlan() != null
                && planId.equals(result.getExecution().getPlan().getId());
    }
}
