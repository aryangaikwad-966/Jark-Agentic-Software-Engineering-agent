package com.example.Jark.service;

import java.util.concurrent.CompletableFuture;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.example.Jark.agent.service.InvestigationAgentService;

/** Runs the synchronous investigation agent off the HTTP request thread. */
@Service
public class InvestigationLaunchService {
    private final InvestigationAgentService investigationAgentService;

    public InvestigationLaunchService(InvestigationAgentService investigationAgentService) {
        this.investigationAgentService = investigationAgentService;
    }

    @Async
    public CompletableFuture<Void> launch(Long repositoryId, String request) {
        investigationAgentService.orchestrateInvestigation(repositoryId, request);
        return CompletableFuture.completedFuture(null);
    }
}
