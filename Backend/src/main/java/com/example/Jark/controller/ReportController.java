package com.example.Jark.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.Jark.dto.ApiResponse;
import com.example.Jark.dto.report.EngineeringReportDTO;
import com.example.Jark.exception.ResourceNotFoundException;
import com.example.Jark.repository.InvestigationRepository;
import com.example.Jark.security.AuthenticatedUser;
import com.example.Jark.service.ReportGenerationService;
import com.example.Jark.service.RepositoryAccessService;

/** Generates a repository-authorized engineering lifecycle report on demand. */
@RestController
@RequestMapping("/api/v1/repositories/{repositoryId}/investigations/{investigationId}/report")
public class ReportController {
    private final InvestigationRepository investigationRepository;
    private final RepositoryAccessService repositoryAccessService;
    private final ReportGenerationService reportGenerationService;

    public ReportController(InvestigationRepository investigationRepository,
            RepositoryAccessService repositoryAccessService, ReportGenerationService reportGenerationService) {
        this.investigationRepository = investigationRepository;
        this.repositoryAccessService = repositoryAccessService;
        this.reportGenerationService = reportGenerationService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<EngineeringReportDTO>> get(
            @PathVariable Long repositoryId, @PathVariable Long investigationId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        repositoryAccessService.requireOwnedRepository(repositoryId, authenticatedUser);
        boolean ownsInvestigation = investigationRepository.findById(investigationId)
                .map(investigation -> repositoryId.equals(investigation.getRepository().getId()))
                .orElse(false);
        if (!ownsInvestigation) {
            throw new ResourceNotFoundException("Investigation", investigationId);
        }
        return ResponseEntity.ok(ApiResponse.success(reportGenerationService.generateReport(investigationId)));
    }
}
