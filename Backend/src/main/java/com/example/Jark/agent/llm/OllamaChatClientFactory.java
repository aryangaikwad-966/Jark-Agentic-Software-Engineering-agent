package com.example.Jark.agent.llm;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.stereotype.Component;

import com.example.Jark.agent.llm.LlmProperties.ModelSpec;

/**
 * ChatClient factory for local Ollama models. The endpoint defaults to the
 * standard Ollama port and can be overridden per model spec.
 */
@Component
public class OllamaChatClientFactory implements ChatClientFactory {

    private static final String DEFAULT_BASE_URL = "http://localhost:11434";

    @Override
    public boolean supports(ModelSpec spec) {
        return "ollama".equalsIgnoreCase(spec.getProvider());
    }

    @Override
    public ChatClient create(ModelSpec spec) {
        OllamaApi api = new OllamaApi(
                spec.getBaseUrl() == null || spec.getBaseUrl().isBlank()
                        ? DEFAULT_BASE_URL
                        : spec.getBaseUrl());
        OllamaOptions options = new OllamaOptions()
                .withModel(spec.getModel())
                .withTemperature(0.2f);
        return ChatClient.builder(new OllamaChatModel(api, options)).build();
    }
}
