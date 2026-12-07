package com.example.Jark.agent.llm;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration for the multi-LLM investigation engine.
 *
 * <p>Models are declared under {@code jark.llm.models}; each entry names a
 * provider ({@code ollama} or {@code openai}), an endpoint, and the concrete
 * model name. No model names are hardcoded in business logic — every call goes
 * through {@link ModelRegistry}.
 */
@Component
@ConfigurationProperties(prefix = "jark.llm")
public class LlmProperties {

    /** Master switch for the multi-model diagnosis/falsification stage. */
    private boolean multiModelEnabled = true;

    /** Configured model participants. Empty means the stage is skipped. */
    private List<ModelSpec> models = new ArrayList<>();

    private Budgets budgets = new Budgets();

    public boolean isMultiModelEnabled() {
        return multiModelEnabled;
    }

    public void setMultiModelEnabled(boolean multiModelEnabled) {
        this.multiModelEnabled = multiModelEnabled;
    }

    public List<ModelSpec> getModels() {
        return models;
    }

    public void setModels(List<ModelSpec> models) {
        this.models = models;
    }

    public Budgets getBudgets() {
        return budgets;
    }

    public void setBudgets(Budgets budgets) {
        this.budgets = budgets;
    }

    /** A single configured model participant. */
    public static class ModelSpec {
        /** Stable identifier used for provenance, e.g. {@code "model-a"}. */
        private String id;
        /** Provider kind: {@code ollama} or {@code openai}. */
        private String provider = "ollama";
        /** Endpoint base URL; provider default used when blank. */
        private String baseUrl;
        /** Concrete model name on the provider, e.g. {@code "llama3.1"}. */
        private String model;
        /** Env-var name holding the API key; never a literal key. */
        private String apiKeyEnv;
        /** Per-call timeout in milliseconds. */
        private long timeoutMs = 60_000;
        /** Roles this model may play: {@code diagnosis}, {@code review}, or both. */
        private List<String> roles = List.of("diagnosis", "review");

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public String getApiKeyEnv() {
            return apiKeyEnv;
        }

        public void setApiKeyEnv(String apiKeyEnv) {
            this.apiKeyEnv = apiKeyEnv;
        }

        public long getTimeoutMs() {
            return timeoutMs;
        }

        public void setTimeoutMs(long timeoutMs) {
            this.timeoutMs = timeoutMs;
        }

        public List<String> getRoles() {
            return roles;
        }

        public void setRoles(List<String> roles) {
            this.roles = roles;
        }

        public boolean hasRole(String role) {
            return roles != null && roles.contains(role);
        }
    }

    /** Hard limits that prevent unbounded model spend and loops. */
    public static class Budgets {
        /** Total model executions (diagnosis + review) per investigation. */
        private int maxModelCalls = 12;
        /** Maximum falsification rounds per hypothesis. */
        private int maxChallengeRounds = 2;
        /** Maximum hypotheses retained per investigation. */
        private int maxHypotheses = 8;
        /** Maximum concurrently executing model calls. */
        private int maxConcurrentModels = 4;

        public int getMaxModelCalls() {
            return maxModelCalls;
        }

        public void setMaxModelCalls(int maxModelCalls) {
            this.maxModelCalls = maxModelCalls;
        }

        public int getMaxChallengeRounds() {
            return maxChallengeRounds;
        }

        public void setMaxChallengeRounds(int maxChallengeRounds) {
            this.maxChallengeRounds = maxChallengeRounds;
        }

        public int getMaxHypotheses() {
            return maxHypotheses;
        }

        public void setMaxHypotheses(int maxHypotheses) {
            this.maxHypotheses = maxHypotheses;
        }

        public int getMaxConcurrentModels() {
            return maxConcurrentModels;
        }

        public void setMaxConcurrentModels(int maxConcurrentModels) {
            this.maxConcurrentModels = maxConcurrentModels;
        }
    }
}
