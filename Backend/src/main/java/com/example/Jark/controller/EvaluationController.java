package com.example.Jark.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.Jark.dto.ApiResponse;
import com.example.Jark.evaluation.remediation.RemediationBenchmarkRunner;
import com.example.Jark.evaluation.remediation.RemediationEvaluationReport;
import com.example.Jark.security.AuthenticatedUser;
import com.example.Jark.service.RepositoryAccessService;

/** Read-only evaluation reports computed from persisted execution evidence. */
@RestController
@RequestMapping("/api/v1/repositories/{repositoryId}/evaluations")
public class EvaluationController {

    private final RepositoryAccessService repositoryAccessService;
    private final RemediationBenchmarkRunner remediationBenchmarkRunner;

    public EvaluationController(RepositoryAccessService repositoryAccessService,
            RemediationBenchmarkRunner remediationBenchmarkRunner) {
        this.repositoryAccessService = repositoryAccessService;
        this.remediationBenchmarkRunner = remediationBenchmarkRunner;
    }

    /**
     * Remediation quality metrics for the repository: fix success, verification
     * pass, regression, repair, rollback, patch correctness, and scope compliance.
     */
    @GetMapping("/remediation")
    public ResponseEntity<ApiResponse<?>> remediationReport(
            @PathVariable Long repositoryId,
            @RequestParam(defaultValue = "json") String format,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        repositoryAccessService.requireOwnedRepository(repositoryId, authenticatedUser);
        RemediationEvaluationReport report = remediationBenchmarkRunner.runForRepository(repositoryId);
        if ("markdown".equalsIgnoreCase(format)) {
            return ResponseEntity.ok(ApiResponse.success(report.toMarkdown()));
        }
        return ResponseEntity.ok(ApiResponse.success(report));
    }
}
