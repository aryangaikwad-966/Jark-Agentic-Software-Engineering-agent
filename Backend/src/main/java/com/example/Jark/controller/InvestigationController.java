package com.example.Jark.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.example.Jark.dto.ApiResponse;
import com.example.Jark.dto.investigation.AgentTraceResponse;
import com.example.Jark.dto.investigation.CreateInvestigationRequest;
import com.example.Jark.dto.investigation.InvestigationAnalysisResponse;
import com.example.Jark.dto.investigation.ReproductionTestResponse;
import com.example.Jark.dto.investigation.InvestigationResponse;
import com.example.Jark.entity.CodeRepository;
import com.example.Jark.exception.ResourceNotFoundException;
import com.example.Jark.repository.AgentTraceRepository;
import com.example.Jark.repository.ChallengeResultRepository;
import com.example.Jark.repository.CodeRepositoryRepository;
import com.example.Jark.repository.HypothesisEvidenceRepository;
import com.example.Jark.repository.HypothesisRepository;
import com.example.Jark.repository.InvestigationRepository;
import com.example.Jark.repository.ModelExecutionRepository;
import com.example.Jark.repository.ReproductionTestRepository;
import com.example.Jark.security.AuthenticatedUser;
import com.example.Jark.service.InvestigationEventService;
import com.example.Jark.service.InvestigationLaunchService;

import jakarta.validation.Valid;

/** Browser API for read-only, evidence-backed investigation and observable trace events. */
@RestController
@RequestMapping("/api/v1/repositories/{repositoryId}/investigations")
public class InvestigationController {
    private final CodeRepositoryRepository codeRepositoryRepository;
    private final InvestigationRepository investigationRepository;
    private final AgentTraceRepository agentTraceRepository;
    private final InvestigationLaunchService investigationLaunchService;
    private final InvestigationEventService investigationEventService;
    private final HypothesisRepository hypothesisRepository;
    private final ChallengeResultRepository challengeResultRepository;
    private final ModelExecutionRepository modelExecutionRepository;
    private final HypothesisEvidenceRepository hypothesisEvidenceRepository;
    private final ReproductionTestRepository reproductionTestRepository;

    public InvestigationController(
            CodeRepositoryRepository codeRepositoryRepository,
            InvestigationRepository investigationRepository,
            AgentTraceRepository agentTraceRepository,
            InvestigationLaunchService investigationLaunchService,
            InvestigationEventService investigationEventService,
            HypothesisRepository hypothesisRepository,
            ChallengeResultRepository challengeResultRepository,
            ModelExecutionRepository modelExecutionRepository,
            HypothesisEvidenceRepository hypothesisEvidenceRepository,
            ReproductionTestRepository reproductionTestRepository) {
        this.codeRepositoryRepository = codeRepositoryRepository;
        this.investigationRepository = investigationRepository;
        this.agentTraceRepository = agentTraceRepository;
        this.investigationLaunchService = investigationLaunchService;
        this.investigationEventService = investigationEventService;
        this.hypothesisRepository = hypothesisRepository;
        this.challengeResultRepository = challengeResultRepository;
        this.modelExecutionRepository = modelExecutionRepository;
        this.hypothesisEvidenceRepository = hypothesisEvidenceRepository;
        this.reproductionTestRepository = reproductionTestRepository;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Void>> start(
            @PathVariable Long repositoryId,
            @Valid @RequestBody CreateInvestigationRequest request,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requireOwnedRepository(repositoryId, authenticatedUser);
        investigationLaunchService.launch(repositoryId, request.request());
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiResponse.success("Investigation started; follow the event stream for status.", null));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<InvestigationResponse>>> list(
            @PathVariable Long repositoryId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requireOwnedRepository(repositoryId, authenticatedUser);
        List<InvestigationResponse> investigations = investigationRepository.findByRepositoryId(repositoryId).stream()
                .map(InvestigationResponse::from).toList();
        return ResponseEntity.ok(ApiResponse.success(investigations));
    }

    @GetMapping("/{investigationId}/traces")
    public ResponseEntity<ApiResponse<List<AgentTraceResponse>>> traces(
            @PathVariable Long repositoryId,
            @PathVariable Long investigationId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requireOwnedInvestigation(repositoryId, investigationId, authenticatedUser);
        List<AgentTraceResponse> traces = agentTraceRepository.findByInvestigationIdOrderByTimestampAsc(investigationId).stream()
                .map(AgentTraceResponse::from).toList();
        return ResponseEntity.ok(ApiResponse.success(traces));
    }

    @GetMapping("/{investigationId}/analysis")
    public ResponseEntity<ApiResponse<InvestigationAnalysisResponse>> analysis(
            @PathVariable Long repositoryId,
            @PathVariable Long investigationId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requireOwnedInvestigation(repositoryId, investigationId, authenticatedUser);
        var hypotheses = hypothesisRepository
                .findByInvestigationIdOrderByCreatedAtAsc(investigationId);
        var evidenceByHypothesis = hypothesisEvidenceRepository
                .findByHypothesis_Investigation_IdOrderByCreatedAtAsc(investigationId).stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        e -> e.getHypothesis().getId()));
        InvestigationAnalysisResponse response = new InvestigationAnalysisResponse(
                hypotheses.stream()
                        .map(h -> InvestigationAnalysisResponse.HypothesisView.from(
                                h, evidenceByHypothesis.getOrDefault(h.getId(), List.of())))
                        .toList(),
                challengeResultRepository
                        .findByHypothesis_Investigation_IdOrderByCreatedAtAsc(investigationId).stream()
                        .map(InvestigationAnalysisResponse.ChallengeView::from).toList(),
                modelExecutionRepository.findByInvestigationIdOrderByCreatedAtAsc(investigationId).stream()
                        .map(InvestigationAnalysisResponse.ModelExecutionView::from).toList());
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/{investigationId}/reproduction-tests")
    public ResponseEntity<ApiResponse<List<ReproductionTestResponse>>> reproductionTests(
            @PathVariable Long repositoryId,
            @PathVariable Long investigationId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requireOwnedInvestigation(repositoryId, investigationId, authenticatedUser);
        List<ReproductionTestResponse> tests = reproductionTestRepository
                .findByInvestigationIdOrderByCreatedAtAsc(investigationId).stream()
                .map(ReproductionTestResponse::from).toList();
        return ResponseEntity.ok(ApiResponse.success(tests));
    }

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(
            @PathVariable Long repositoryId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requireOwnedRepository(repositoryId, authenticatedUser);
        return investigationEventService.subscribe(repositoryId);
    }

    private CodeRepository requireOwnedRepository(Long repositoryId, AuthenticatedUser authenticatedUser) {
        if (authenticatedUser == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication is required");
        }
        CodeRepository repository = codeRepositoryRepository.findById(repositoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Repository", repositoryId));
        if (repository.getUser() == null || !authenticatedUser.id().equals(repository.getUser().getId())) {
            throw new ResourceNotFoundException("Repository", repositoryId);
        }
        return repository;
    }

    private void requireOwnedInvestigation(Long repositoryId, Long investigationId, AuthenticatedUser authenticatedUser) {
        requireOwnedRepository(repositoryId, authenticatedUser);
        boolean belongsToRepository = investigationRepository.findById(investigationId)
                .map(investigation -> repositoryId.equals(investigation.getRepository().getId()))
                .orElse(false);
        if (!belongsToRepository) {
            throw new ResourceNotFoundException("Investigation", investigationId);
        }
    }
}
