package com.example.Jark.service.reproduction;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Structured output contract for the reproduction-test generation prompt.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GeneratedTestSpec(
        String testFilePath,
        String testPackage,
        String testClassName,
        String expectedBehavior,
        String testSource
) {
}
