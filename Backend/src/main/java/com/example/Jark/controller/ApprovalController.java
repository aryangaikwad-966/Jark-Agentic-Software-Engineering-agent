package com.example.Jark.controller;

import com.example.Jark.dto.ApiResponse;
import com.example.Jark.dto.approval.ApprovalResponse;
import com.example.Jark.entity.Approval;
import com.example.Jark.entity.Investigation;
import com.example.Jark.repository.ApprovalRepository;
import com.example.Jark.repository.InvestigationRepository;
import com.example.Jark.service.ApprovalService;
import com.example.Jark.service.RepositoryAccessService;
import com.example.Jark.repository.PlanRepository;
import com.example.Jark.exception.ResourceNotFoundException;
import com.example.Jark.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API for managing engineering plan approvals.
 * Prevents code modification without explicit user consent.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/approvals")
@RequiredArgsConstructor
public class ApprovalController {

    private final ApprovalService approvalService;
    private final PlanRepository planRepository;
    private final RepositoryAccessService repositoryAccessService;
    private final ApprovalRepository approvalRepository;
    private final InvestigationRepository investigationRepository;

    /**
     * Approves an engineering plan.
     *
     * @param planId the plan ID
     * @param comments optional user comments
     * @param repositoryContext repository context for verification
     * @param workspaceContext workspace path for verification
     * @return the created Approval
     */
    @PostMapping("/approve")
    public ResponseEntity<ApiResponse<ApprovalResponse>> approvePlan(
            @RequestParam Long planId,
            @RequestParam(required = false) String comments,
            @RequestParam(required = false) String repositoryContext,
            @RequestParam(required = false) String workspaceContext,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        Long userId = requirePlanOwner(planId, authenticatedUser);
        
        log.info("POST /api/v1/approvals/approve - planId={}, userId={}", planId, userId);
        
        Approval approval = approvalService.approvePlan(
                planId, userId, comments, repositoryContext, workspaceContext);
        
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Plan approved successfully", ApprovalResponse.from(approval)));
    }

    /**
     * Rejects an engineering plan.
     *
     * @param planId the plan ID
     * @param comments user comments explaining the rejection
     * @return the created Approval
     */
    @PostMapping("/reject")
    public ResponseEntity<ApiResponse<ApprovalResponse>> rejectPlan(
            @RequestParam Long planId,
            @RequestParam(required = false) String comments,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        Long userId = requirePlanOwner(planId, authenticatedUser);
        
        log.info("POST /api/v1/approvals/reject - planId={}, userId={}", planId, userId);
        
        Approval approval = approvalService.rejectPlan(planId, userId, comments);
        
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Plan rejected successfully", ApprovalResponse.from(approval)));
    }

    /**
     * Gets all approvals for a plan.
     *
     * @param planId the plan ID
     * @return list of approvals
     */
    @GetMapping("/plan/{planId}")
    public ResponseEntity<ApiResponse<List<ApprovalResponse>>> getApprovalsForPlan(
            @PathVariable Long planId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requirePlanOwner(planId, authenticatedUser);
        log.info("GET /api/v1/approvals/plan/{}", planId);
        
        List<ApprovalResponse> approvals = approvalService.getApprovalsForPlan(planId).stream().map(ApprovalResponse::from).toList();
        return ResponseEntity.ok(ApiResponse.success(approvals));
    }

    /**
     * Gets approved approvals for a plan.
     *
     * @param planId the plan ID
     * @return list of approved approvals
     */
    @GetMapping("/plan/{planId}/approved")
    public ResponseEntity<ApiResponse<List<ApprovalResponse>>> getApprovedApprovalsForPlan(
            @PathVariable Long planId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requirePlanOwner(planId, authenticatedUser);
        log.info("GET /api/v1/approvals/plan/{}/approved", planId);
        
        List<ApprovalResponse> approvals = approvalService.getApprovedApprovalsForPlan(planId).stream().map(ApprovalResponse::from).toList();
        return ResponseEntity.ok(ApiResponse.success(approvals));
    }

    /**
     * Gets approval status for a plan.
     *
     * @param planId the plan ID
     * @return APPROVED, REJECTED, or PENDING_REVIEW
     */
    @GetMapping("/plan/{planId}/status")
    public ResponseEntity<ApiResponse<String>> getPlanApprovalStatus(
            @PathVariable Long planId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requirePlanOwner(planId, authenticatedUser);
        log.info("GET /api/v1/approvals/plan/{}/status", planId);
        
        String status = approvalService.getPlanApprovalStatus(planId);
        return ResponseEntity.ok(ApiResponse.success(status));
    }

    /**
     * Gets all approvals for a user.
     *
     * @param userId the user ID
     * @return list of approvals
     */
    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse<List<ApprovalResponse>>> getApprovalsForUser(
            @PathVariable Long userId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requireAuthenticatedUser(userId, authenticatedUser);
        log.info("GET /api/v1/approvals/user/{}", userId);
        
        List<ApprovalResponse> approvals = approvalService.getApprovalsForUser(userId).stream().map(ApprovalResponse::from).toList();
        return ResponseEntity.ok(ApiResponse.success(approvals));
    }

    /**
     * Gets all approved approvals for an investigation.
     *
     * @param investigationId the investigation ID
     * @return list of approved approvals
     */
    @GetMapping("/investigation/{investigationId}/approved")
    public ResponseEntity<ApiResponse<List<ApprovalResponse>>> getApprovedApprovalsForInvestigation(
            @PathVariable Long investigationId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        requireInvestigationOwner(investigationId, authenticatedUser);
        log.info("GET /api/v1/approvals/investigation/{}/approved", investigationId);
        
        List<ApprovalResponse> approvals = approvalService.getApprovedApprovalsForInvestigation(investigationId).stream().map(ApprovalResponse::from).toList();
        return ResponseEntity.ok(ApiResponse.success(approvals));
    }

    /**
     * Marks an approval as used for remediation.
     *
     * @param approvalId the approval ID
     * @return success response
     */
    @PostMapping("/{approvalId}/mark-used")
    public ResponseEntity<ApiResponse<Void>> markApprovalAsUsed(
            @PathVariable Long approvalId,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        Approval approval = approvalRepository.findById(approvalId)
                .orElseThrow(() -> new ResourceNotFoundException("Approval", approvalId));
        requirePlanOwner(approval.getPlan().getId(), authenticatedUser);
        log.info("POST /api/v1/approvals/{}/mark-used", approvalId);
        
        approvalService.markApprovalAsUsed(approvalId);
        return ResponseEntity.ok(ApiResponse.success("Approval marked as used for remediation", null));
    }

    private Long requirePlanOwner(Long planId, AuthenticatedUser authenticatedUser) {
        if (authenticatedUser == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication is required");
        }
        var plan = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan", planId));
        repositoryAccessService.requireOwnedRepository(plan.getFinding().getRepository().getId(), authenticatedUser);
        return authenticatedUser.id();
    }

    private void requireAuthenticatedUser(Long userId, AuthenticatedUser authenticatedUser) {
        if (authenticatedUser == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication is required");
        }
        if (!userId.equals(authenticatedUser.id())) {
            throw new org.springframework.security.access.AccessDeniedException("Cannot access another user's approvals");
        }
    }

    private void requireInvestigationOwner(Long investigationId, AuthenticatedUser authenticatedUser) {
        if (authenticatedUser == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication is required");
        }
        Investigation investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation", investigationId));
        if (investigation.getRepository() == null) {
            throw new ResourceNotFoundException("Investigation", investigationId);
        }
        repositoryAccessService.requireOwnedRepository(investigation.getRepository().getId(), authenticatedUser);
    }
}
