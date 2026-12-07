package com.example.Jark.agent.llm;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;

import com.example.Jark.agent.llm.LlmProperties.ModelSpec;

/**
 * Executes bounded, timed-out model calls. Every call — success or failure —
 * produces a {@link ModelExecutionResult}; failures are never converted into
 * silent successes.
 */
@Service
public class ModelExecutionService {

    private final ModelRegistry registry;
    private final ExecutorService executor;
    private final AtomicInteger callBudget;

    public ModelExecutionService(ModelRegistry registry) {
        this.registry = registry;
        this.executor = Executors.newFixedThreadPool(
                Math.max(1, registry.maxConcurrentModels()),
                runnable -> {
                    Thread thread = new Thread(runnable, "jark-llm-" + System.nanoTime());
                    thread.setDaemon(true);
                    return thread;
                });
        this.callBudget = new AtomicInteger(registry.maxModelCalls());
    }

    /** Resets the per-investigation call budget. Invoke once per investigation. */
    public void resetBudget() {
        callBudget.set(registry.maxModelCalls());
    }

    public boolean budgetExhausted() {
        return callBudget.get() <= 0;
    }

    /**
     * Runs a single model call with the spec's timeout. Returns a failed
     * result (never throws for provider problems) when the budget is exhausted,
     * the provider is unsupported, or the call times out / errors.
     */
    public ModelExecutionResult execute(ModelSpec spec, String purpose,
                                        String systemPrompt, String userPrompt) {
        if (budgetExhausted()) {
            return failure(spec, purpose, "Model call budget exhausted", 0, 0);
        }
        callBudget.decrementAndGet();

        var client = registry.clientFor(spec);
        if (client.isEmpty()) {
            return failure(spec, purpose,
                    "No ChatClientFactory supports provider '" + spec.getProvider() + "'", 0, 0);
        }

        long start = System.currentTimeMillis();
        // messages() bypasses PromptTemplate processing — prompts legitimately
        // contain JSON braces that would break template parsing.
        Callable<String> call = () -> client.get().prompt()
                .messages(new SystemMessage(systemPrompt), new UserMessage(userPrompt))
                .call()
                .content();

        Future<String> future = executor.submit(call);
        try {
            String content = future.get(spec.getTimeoutMs(), TimeUnit.MILLISECONDS);
            return new ModelExecutionResult(
                    spec.getId(), spec.getProvider(), spec.getModel(), purpose,
                    content != null && !content.isBlank(), content,
                    content == null || content.isBlank() ? "Empty model response" : null,
                    System.currentTimeMillis() - start, 1);
        } catch (TimeoutException e) {
            future.cancel(true);
            return failure(spec, purpose,
                    "Model call timed out after " + spec.getTimeoutMs() + "ms",
                    System.currentTimeMillis() - start, 1);
        } catch (Exception e) {
            return failure(spec, purpose,
                    e.getClass().getSimpleName() + ": " + e.getMessage(),
                    System.currentTimeMillis() - start, 1);
        }
    }

    private ModelExecutionResult failure(ModelSpec spec, String purpose, String error,
                                         long latencyMillis, int attempts) {
        return new ModelExecutionResult(
                spec.getId(), spec.getProvider(), spec.getModel(), purpose,
                false, null, error, latencyMillis, attempts);
    }
}
