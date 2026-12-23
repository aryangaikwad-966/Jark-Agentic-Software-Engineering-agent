package com.example.Jark.evidence.model;

/**
 * Maps free-text finding descriptions to the issue-type vocabulary used by
 * {@link com.example.Jark.entity.Finding} and plan generation
 * (SECURITY, VALIDATION, ARCHITECTURE, ERROR_HANDLING).
 */
public final class IssueTypes {

    private IssueTypes() {
    }

    public static String fromText(String text) {
        if (text == null || text.isBlank()) {
            return "GENERAL";
        }
        String lower = text.toLowerCase();
        if (containsAny(lower, "secur", "authoriz", "authenticat", "preauthorize", "vulnerab",
                "injection", "xss", "csrf", "unauthorized", "permission")) {
            return "SECURITY";
        }
        if (containsAny(lower, "validat", "input", "constraint", "sanitiz", "boundary")) {
            return "VALIDATION";
        }
        if (containsAny(lower, "exception", "error handling", "try-catch", "catch block", "null pointer")) {
            return "ERROR_HANDLING";
        }
        if (containsAny(lower, "architect", "coupling", "dependency", "refactor", "design")) {
            return "ARCHITECTURE";
        }
        return "GENERAL";
    }

    private static boolean containsAny(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }
}
