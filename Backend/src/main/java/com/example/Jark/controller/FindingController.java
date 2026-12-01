package com.example.Jark.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.Jark.dto.ApiResponse;
import com.example.Jark.dto.finding.EvidenceResponse;
import com.example.Jark.dto.finding.FindingResponse;
import com.example.Jark.entity.Finding;
import com.example.Jark.exception.ResourceNotFoundException;
import com.example.Jark.repository.EvidenceRepository;
import com.example.Jark.repository.FindingRepository;
import com.example.Jark.security.AuthenticatedUser;
import com.example.Jark.service.RepositoryAccessService;

/** Read-only, repository-authorized finding and evidence API. */
@RestController
@RequestMapping("/api/v1/repositories/{repositoryId}/findings")
public class FindingController {
    private final FindingRepository findingRepository;
    private final EvidenceRepository evidenceRepository;
    private final RepositoryAccessService repositoryAccessService;

    public FindingController(FindingRepository findingRepository, EvidenceRepository evidenceRepository,
            RepositoryAccessService repositoryAccessService) {
        this.findingRepository = findingRepository;
        this.evidenceRepository = evidenceRepository;
        this.repositoryAccessService = repositoryAccessService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<FindingResponse>>> list(
            @PathVariable Long repositoryId, @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        repositoryAccessService.requireOwnedRepository(repositoryId, authenticatedUser);
        List<FindingResponse> findings = findingRepository.findByRepositoryId(repositoryId).stream()
                .map(FindingResponse::from).toList();
        return ResponseEntity.ok(ApiResponse.success(findings));
    }

    @GetMapping("/{findingId}/evidence")
    public ResponseEntity<ApiResponse<List<EvidenceResponse>>> evidence(
            @PathVariable Long repositoryId, @PathVariable Long findingId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        repositoryAccessService.requireOwnedRepository(repositoryId, authenticatedUser);
        Finding finding = findingRepository.findById(findingId)
                .filter(candidate -> repositoryId.equals(candidate.getRepository().getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Finding", findingId));
        List<EvidenceResponse> evidence = evidenceRepository.findByFindingId(finding.getId()).stream()
                .map(EvidenceResponse::from).toList();
        return ResponseEntity.ok(ApiResponse.success(evidence));
    }
}
