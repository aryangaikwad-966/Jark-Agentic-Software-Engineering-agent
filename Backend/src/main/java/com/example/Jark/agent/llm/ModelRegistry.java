package com.example.Jark.agent.llm;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import com.example.Jark.agent.llm.LlmProperties.ModelSpec;

/**
 * Registry of configured model participants. Resolves {@link ChatClient}
 * instances lazily and caches them per model id. No model name is hardcoded
 * outside {@code jark.llm.models} configuration.
 */
@Service
public class ModelRegistry {

    private final LlmProperties properties;
    private final List<ChatClientFactory> factories;
    private final Map<String, ChatClient> clients = new ConcurrentHashMap<>();

    public ModelRegistry(LlmProperties properties, List<ChatClientFactory> factories) {
        this.properties = properties;
        this.factories = factories;
    }

    public boolean isEnabled() {
        return properties.isMultiModelEnabled() && !properties.getModels().isEmpty();
    }

    public List<ModelSpec> diagnosisModels() {
        return properties.getModels().stream().filter(m -> m.hasRole("diagnosis")).toList();
    }

    public List<ModelSpec> reviewModels() {
        return properties.getModels().stream().filter(m -> m.hasRole("review")).toList();
    }

    public Optional<ModelSpec> find(String id) {
        return properties.getModels().stream().filter(m -> m.getId().equals(id)).findFirst();
    }

    /**
     * Returns a chat client for the given model spec, or empty when no factory
     * supports its provider.
     */
    public Optional<ChatClient> clientFor(ModelSpec spec) {
        return factories.stream().filter(f -> f.supports(spec)).findFirst()
                .map(factory -> clients.computeIfAbsent(spec.getId(), id -> factory.create(spec)));
    }

    public int maxModelCalls() {
        return properties.getBudgets().getMaxModelCalls();
    }

    public int maxChallengeRounds() {
        return properties.getBudgets().getMaxChallengeRounds();
    }

    public int maxHypotheses() {
        return properties.getBudgets().getMaxHypotheses();
    }

    public int maxConcurrentModels() {
        return properties.getBudgets().getMaxConcurrentModels();
    }
}
