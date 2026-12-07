package com.example.Jark.service.reproduction;

import java.util.List;
import java.util.Locale;

/**
 * Validates LLM-generated test code before it is allowed anywhere near a build.
 * Rejects anything that is not a plain JUnit 5 test file under src/test/java,
 * or that contains constructs capable of harming the sandbox or faking results.
 */
public final class GeneratedTestValidator {

    private static final List<String> FORBIDDEN_TOKENS = List.of(
            "system.exit", "runtime.getruntime().exec", "processbuilder",
            "files.delete", "files.write", "files.createfile",
            "@disabled", "assumetrue", "assumefalse", "assumptions",
            "mockito.mockstatic", "powermock",
            "thread.sleep", "system.loadlibrary", "native ");

    private GeneratedTestValidator() {
    }

    /**
     * @return null when valid, otherwise a human-readable rejection reason.
     */
    public static String validate(GeneratedTestSpec spec) {
        if (spec == null) {
            return "No test specification produced";
        }
        String path = spec.testFilePath() == null ? "" : spec.testFilePath().trim();
        String source = spec.testSource() == null ? "" : spec.testSource();

        if (path.isBlank()) {
            return "Missing testFilePath";
        }
        String normalized = path.replace('\\', '/');
        if (!normalized.startsWith("src/test/java/") || !normalized.endsWith("Test.java")) {
            return "Test file must live under src/test/java/ and end with Test.java: " + path;
        }
        if (normalized.contains("..") || normalized.contains("//")) {
            return "Test file path contains traversal: " + path;
        }

        String lower = source.toLowerCase(Locale.ROOT);
        if (!lower.contains("org.junit.jupiter.api.test") && !lower.contains("@test")) {
            return "Generated source does not contain a JUnit 5 @Test";
        }
        if (source.length() > 60_000) {
            return "Generated test source exceeds 60KB limit";
        }
        for (String token : FORBIDDEN_TOKENS) {
            if (lower.contains(token)) {
                return "Generated test contains forbidden construct: " + token;
            }
        }
        // The test must assert something — a test without assertions proves nothing.
        if (!lower.contains("assert") && !lower.contains("verify(") && !lower.contains("expect")) {
            return "Generated test contains no assertions";
        }
        return null;
    }
}
