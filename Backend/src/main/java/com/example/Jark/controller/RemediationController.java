package com.example.Jark.controller;

import java.util.List;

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
import com.example.Jark.entity.CodeRepository;
import com.example.Jark.entity.Plan;
import com.example.Jark.exception.ResourceNotFoundException;
import com.example.Jark.repository.PlanRepository;
import com.example.Jark.repository.RemediationRepository;
import com.example.Jark.security.AuthenticatedUser;
import com.example.Jark.service.RemediationService;
import com.example.Jark.service.RepositoryAccessService;

/** Starts and reads remediation only for an explicitly approved, owned plan. */
@RestController
@RequestMapping("/api/v1/repositories/{repositoryId}/plans/{planId}/remediations")
public class RemediationController {
    private final PlanRepository planRepository;
    private final RemediationRepository remediationRepository;
    private final RemediationService remediationService;
    private final RepositoryAccessService repositoryAccessService;

    public RemediationController(PlanRepository planRepository, RemediationRepository remediationRepository,
            RemediationService remediationService, RepositoryAccessService repositoryAccessService) {
        this.planRepository = planRepository;
        this.remediationRepository = remediationRepository;
        this.remediationService = remediationService;
        this.repositoryAccessService = repositoryAccessService;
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
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Remediation completed; inspect its diff and verification before accepting it.",
                RemediationResponse.from(remediationService.applyRemediation(planId, null, repository.getLocalPath()))));
    }

    private Plan requireOwnedPlan(Long repositoryId, Long planId, AuthenticatedUser authenticatedUser) {
        repositoryAccessService.requireOwnedRepository(repositoryId, authenticatedUser);
        return planRepository.findById(planId)
                .filter(plan -> plan.getFinding() != null && plan.getFinding().getRepository() != null
                        && repositoryId.equals(plan.getFinding().getRepository().getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Plan", planId));
    }
}
