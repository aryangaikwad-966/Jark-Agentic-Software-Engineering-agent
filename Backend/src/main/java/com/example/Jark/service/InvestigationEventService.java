package com.example.Jark.service;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.example.Jark.dto.investigation.AgentTraceResponse;

/** Maintains short-lived SSE subscriptions for repository-owned investigation events. */
@Service
public class InvestigationEventService {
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

    public void publishTrace(Long repositoryId, AgentTraceResponse trace) {
        send(repositoryId, "trace", trace);
    }

    public void publishStatus(Long repositoryId, Long investigationId, String status) {
        send(repositoryId, "status", Map.of("investigationId", investigationId, "status", status));
    }

    private void send(Long repositoryId, String name, Object body) {
        Set<SseEmitter> emitters = emittersByRepository.getOrDefault(repositoryId, Set.of());
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name(name).data(body));
            } catch (IOException exception) {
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
