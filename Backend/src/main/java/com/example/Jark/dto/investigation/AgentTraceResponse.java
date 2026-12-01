package com.example.Jark.dto.investigation;

import java.time.LocalDateTime;

import com.example.Jark.entity.AgentTrace;

/** User-visible agent action/observation record, with no chain-of-thought payload. */
public record AgentTraceResponse(
        Long id,
        String stepType,
        String description,
        String observation,
        LocalDateTime timestamp) {
    public static AgentTraceResponse from(AgentTrace trace) {
        return new AgentTraceResponse(
                trace.getId(), trace.getStepType(), trace.getStepDescription(), trace.getObservation(), trace.getTimestamp());
    }
}
