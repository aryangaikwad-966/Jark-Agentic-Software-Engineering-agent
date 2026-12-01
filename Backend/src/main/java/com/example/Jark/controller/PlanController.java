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
import com.example.Jark.dto.plan.PlanResponse;
import com.example.Jark.entity.Finding;
import com.example.Jark.exception.ResourceNotFoundException;
import com.example.Jark.repository.FindingRepository;
import com.example.Jark.repository.InvestigationRepository;
import com.example.Jark.repository.PlanRepository;
import com.example.Jark.security.AuthenticatedUser;
import com.example.Jark.service.PlanGenerationService;
import com.example.Jark.service.RepositoryAccessService;

/** Plan generation/read API protected by repository ownership. */
@RestController
@RequestMapping("/api/v1/repositories/{repositoryId}/plans")
public class PlanController {
    private final PlanRepository planRepository;
    private final FindingRepository findingRepository;
    private final InvestigationRepository investigationRepository;
    private final PlanGenerationService planGenerationService;
    private final RepositoryAccessService repositoryAccessService;

    public PlanController(PlanRepository planRepository, FindingRepository findingRepository,
            InvestigationRepository investigationRepository, PlanGenerationService planGenerationService,
            RepositoryAccessService repositoryAccessService) {
        this.planRepository = planRepository;
        this.findingRepository = findingRepository;
        this.investigationRepository = investigationRepository;
        this.planGenerationService = planGenerationService;
        this.repositoryAccessService = repositoryAccessService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<PlanResponse>>> list(
            @PathVariable Long repositoryId, @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        repositoryAccessService.requireOwnedRepository(repositoryId, authenticatedUser);
        List<PlanResponse> plans = investigationRepository.findByRepositoryId(repositoryId).stream()
                .flatMap(investigation -> planRepository.findByInvestigationId(investigation.getId()).stream())
                .map(PlanResponse::from).toList();
        return ResponseEntity.ok(ApiResponse.success(plans));
    }

    @PostMapping("/findings/{findingId}")
    public ResponseEntity<ApiResponse<PlanResponse>> generate(
            @PathVariable Long repositoryId, @PathVariable Long findingId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        repositoryAccessService.requireOwnedRepository(repositoryId, authenticatedUser);
        Finding finding = findingRepository.findById(findingId)
                .filter(candidate -> repositoryId.equals(candidate.getRepository().getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Finding", findingId));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Engineering plan generated", PlanResponse.from(planGenerationService.generatePlanFromFinding(finding.getId()))));
    }
}
