package com.example.Jark.agent.llm;

/**
 * Outcome of one bounded model execution. A failed execution is recorded
 * explicitly — it never silently becomes a successful diagnosis.
 */
public record ModelExecutionResult(

        /** Configured model id from {@code jark.llm.models}. */
        String modelId,

        String provider,

        String modelName,

        /** Purpose of this call: {@code diagnosis} or {@code review}. */
        String purpose,

        boolean success,

        /** Raw model output when successful. */
        String content,

        /** Failure description when unsuccessful. */
        String error,

        long latencyMillis,

        int attempts
) {
}
