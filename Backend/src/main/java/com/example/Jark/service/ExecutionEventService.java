package com.example.Jark.service;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.example.Jark.dto.remediation.RemediationResponse;
import com.example.Jark.dto.remediation.VerificationResponse;
import com.example.Jark.entity.Remediation;
import com.example.Jark.entity.VerificationResult;

/** Maintains repository-scoped SSE subscriptions for remediation execution state. */
@Service
public class ExecutionEventService {
    private static final long SSE_TIMEOUT_MILLIS = 30 * 60 * 1000L;
    private final Map<Long, Set<SseEmitter>> emittersByRepository = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long repositoryId) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
        Set<SseEmitter> emitters = emittersByRepository.computeIfAbsent(repositoryId, ignored -> ConcurrentHashMap.newKeySet());
        emitters.add(emitter);
        Runnable remove = () -> remove(repositoryId, emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(ignored -> remove.run());
        try {
            emitter.send(SseEmitter.event().name("connected").data(Map.of("repositoryId", repositoryId)));
        } catch (IOException exception) {
            remove.run();
        }
        return emitter;
    }

    public void publishRemediation(Remediation remediation) {
        Long repositoryId = repositoryId(remediation);
        if (repositoryId != null) {
            send(repositoryId, "remediation", Map.of("remediation", RemediationResponse.from(remediation)));
        }
    }

    public void publishRemediationStatus(Remediation remediation, String status) {
        publishStatus(repositoryId(remediation), status);
    }

    public void publishRemediationError(Remediation remediation, String message) {
        publishError(repositoryId(remediation), message);
    }

    public void publishVerification(VerificationResult result) {
        Long repositoryId = repositoryId(result);
        if (repositoryId != null) {
            send(repositoryId, "verification", Map.of("verification", VerificationResponse.from(result)));
        }
    }

    public void publishStatus(Long repositoryId, String status) {
        if (repositoryId != null) {
            send(repositoryId, "status", Map.of("status", status));
        }
    }

    public void publishError(Long repositoryId, String message) {
        if (repositoryId != null) {
            send(repositoryId, "error", Map.of("message", message == null ? "Execution failed" : message));
        }
    }

    private Long repositoryId(Remediation remediation) {
        if (remediation == null || remediation.getPlan() == null || remediation.getPlan().getInvestigation() == null
                || remediation.getPlan().getInvestigation().getRepository() == null) {
            return null;
        }
        return remediation.getPlan().getInvestigation().getRepository().getId();
    }

    private Long repositoryId(VerificationResult result) {
        if (result == null) {
            return null;
        }
        if (result.getRemediation() != null) {
            return repositoryId(result.getRemediation());
        }
        if (result.getExecution() != null && result.getExecution().getPlan() != null
                && result.getExecution().getPlan().getInvestigation() != null
                && result.getExecution().getPlan().getInvestigation().getRepository() != null) {
            return result.getExecution().getPlan().getInvestigation().getRepository().getId();
        }
        return null;
    }

    private void send(Long repositoryId, String name, Object body) {
        Set<SseEmitter> emitters = emittersByRepository.getOrDefault(repositoryId, Set.of());
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name(name).data(body));
            } catch (IOException | IllegalStateException exception) {
                remove(repositoryId, emitter);
            }
        }
    }

    private void remove(Long repositoryId, SseEmitter emitter) {
        Set<SseEmitter> emitters = emittersByRepository.get(repositoryId);
        if (emitters == null) {
            return;
        }
        emitters.remove(emitter);
        if (emitters.isEmpty()) {
            emittersByRepository.remove(repositoryId, emitters);
        }
    }
}
