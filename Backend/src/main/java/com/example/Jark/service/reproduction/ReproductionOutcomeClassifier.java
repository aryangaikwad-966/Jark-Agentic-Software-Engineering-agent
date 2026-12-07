package com.example.Jark.service.reproduction;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.Jark.entity.ReproductionTest;

/**
 * Classifies Maven/Surefire output from a reproduction-test run into one of the
 * five honest outcomes. A test failure is NEVER treated as proof of the defect
 * unless the failure is an assertion failure attributable to the generated test.
 */
final class ReproductionOutcomeClassifier {

    private static final Pattern TESTS_RUN = Pattern.compile(
            "Tests run:\\s*(\\d+),\\s*Failures:\\s*(\\d+),\\s*Errors:\\s*(\\d+)");
    private static final Pattern ASSERTION_FAILURE = Pattern.compile(
            "org\\.opentest4j\\.AssertionFailedError|junit\\.framework\\.AssertionFailedError|"
                    + "java\\.lang\\.AssertionError");

    private ReproductionOutcomeClassifier() {
    }

    /**
     * @param exitCode Maven exit code (124 = sandbox timeout)
     * @param output   combined stdout/stderr
     * @param testClassName simple class name of the generated test
     */
    static Classification classify(int exitCode, String output, String testClassName) {
        String out = output == null ? "" : output;
        String lower = out.toLowerCase(Locale.ROOT);

        // Infrastructure-level failures: the test could not even be evaluated.
        if (lower.contains("could not find or load main class")
                || lower.contains("failed to find a docker environment")
                || exitCode == 124) {
            return new Classification(ReproductionTest.OUTCOME_BLOCKED,
                    "Test execution infrastructure failed: " + firstMeaningfulLine(out));
        }

        // Compilation problems mean the generated test itself is invalid.
        if (lower.contains("compilation error")
                || lower.contains("cannot find symbol")
                || lower.contains("package does not exist")
                || lower.contains("illegal start")) {
            return new Classification(ReproductionTest.OUTCOME_INVALID,
                    "Generated test failed to compile: " + firstMeaningfulLine(out));
        }

        Matcher matcher = TESTS_RUN.matcher(out);
        boolean testRan = false;
        int testsRun = 0;
        int failures = 0;
        int errors = 0;
        while (matcher.find()) {
            // Only trust the aggregate that mentions our test class context; surefire
            // prints per-class lines then a summary — take the LAST match (the summary).
            testsRun = Integer.parseInt(matcher.group(1));
            failures = Integer.parseInt(matcher.group(2));
            errors = Integer.parseInt(matcher.group(3));
            testRan = true;
        }

        if (!testRan) {
            // Maven may fail before surefire (e.g. "No tests matching pattern").
            if (lower.contains("no tests") || lower.contains("failifnospecifiedtests")
                    || lower.contains("there are test failures")) {
                return new Classification(ReproductionTest.OUTCOME_INVALID,
                        "Generated test did not execute: " + firstMeaningfulLine(out));
            }
            return new Classification(ReproductionTest.OUTCOME_INVALID,
                    "No surefire results found in build output: " + firstMeaningfulLine(out));
        }

        if (exitCode == 0 && failures == 0 && errors == 0 && testsRun > 0) {
            return new Classification(ReproductionTest.OUTCOME_NOT_REPRODUCED,
                    "Generated test passed — the reported defect was not reproduced "
                            + "(" + testsRun + " test(s) run).");
        }

        if (exitCode == 0) {
            // Build succeeded but our test did not actually run.
            return new Classification(ReproductionTest.OUTCOME_INVALID,
                    "Build succeeded but the generated test did not run (Tests run: "
                            + testsRun + ").");
        }

        // Non-zero exit with surefire results: decide reproduced vs unrelated.
        boolean mentionsTest = testClassName == null
                || out.contains(testClassName);
        boolean assertionFailure = ASSERTION_FAILURE.matcher(out).find();

        if (assertionFailure && mentionsTest) {
            return new Classification(ReproductionTest.OUTCOME_REPRODUCED,
                    "Assertion failure in generated test demonstrates the reported defect. "
                            + "Tests run: " + testsRun + ", failures: " + failures
                            + ", errors: " + errors + ".");
        }

        if (errors > 0 && !assertionFailure) {
            return new Classification(ReproductionTest.OUTCOME_INVALID,
                    "Test errored for a non-assertion reason (setup/context/unrelated failure) — "
                            + "not treated as defect evidence. " + firstMeaningfulLine(out));
        }

        if (failures > 0 && !assertionFailure) {
            return new Classification(ReproductionTest.OUTCOME_INVALID,
                    "Test failed without an assertion error — failure reason is unrelated or "
                            + "inconclusive: " + firstMeaningfulLine(out));
        }

        return new Classification(ReproductionTest.OUTCOME_INVALID,
                "Unclassifiable test run (exit " + exitCode + "): " + firstMeaningfulLine(out));
    }

    private static String firstMeaningfulLine(String output) {
        for (String line : output.split("\n")) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith("[") && trimmed.length() < 300) {
                return trimmed;
            }
        }
        return "(no output)";
    }

    record Classification(String outcome, String analysis) {
    }
}
