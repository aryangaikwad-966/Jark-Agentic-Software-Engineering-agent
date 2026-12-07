package com.example.Jark.agent.llm;

import org.springframework.ai.chat.client.ChatClient;

import com.example.Jark.agent.llm.LlmProperties.ModelSpec;

/**
 * Builds a {@link ChatClient} for a configured model. Implementations translate
 * a {@link ModelSpec} into a provider-specific Spring AI chat model.
 */
public interface ChatClientFactory {

    /**
     * @return true when this factory handles the spec's provider kind.
     */
    boolean supports(ModelSpec spec);

    /**
     * Creates a chat client for the given model spec. API keys are resolved
     * from environment variables named by {@link ModelSpec#getApiKeyEnv()}.
     */
    ChatClient create(ModelSpec spec);
}
