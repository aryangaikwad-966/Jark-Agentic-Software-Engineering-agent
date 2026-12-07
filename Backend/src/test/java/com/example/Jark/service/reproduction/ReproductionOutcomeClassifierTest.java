package com.example.Jark.service.reproduction;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.example.Jark.entity.ReproductionTest;

class ReproductionOutcomeClassifierTest {

    @Test
    void assertionFailureIsDefectReproduced() {
        String output = """
                [INFO] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0
                [ERROR] XxxReproTest.deleteUserRequiresAdmin -- Time elapsed: 0.1 s <<< FAILURE!
                org.opentest4j.AssertionFailedError: expected: <403> but was: <200>
                """;
        var c = ReproductionOutcomeClassifier.classify(1, output, "XxxReproTest");
        assertEquals(ReproductionTest.OUTCOME_REPRODUCED, c.outcome());
    }

    @Test
    void passingTestIsDefectNotReproduced() {
        String output = """
                [INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
                [INFO] BUILD SUCCESS
                """;
        var c = ReproductionOutcomeClassifier.classify(0, output, "XxxReproTest");
        assertEquals(ReproductionTest.OUTCOME_NOT_REPRODUCED, c.outcome());
    }

    @Test
    void compilationErrorIsTestInvalid() {
        String output = """
                [ERROR] COMPILATION ERROR
                [ERROR] /workspace/src/test/java/XxxReproTest.java:[10,5] cannot find symbol
                [INFO] BUILD FAILURE
                """;
        var c = ReproductionOutcomeClassifier.classify(1, output, "XxxReproTest");
        assertEquals(ReproductionTest.OUTCOME_INVALID, c.outcome());
    }

    @Test
    void nonAssertionErrorIsInvalidNotReproduced() {
        String output = """
                [INFO] Tests run: 1, Failures: 0, Errors: 1, Skipped: 0
                [ERROR] XxxReproTest.contextLoads -- Time elapsed: 0.5 s <<< ERROR!
                java.lang.NullPointerException: Cannot invoke method on null
                """;
        var c = ReproductionOutcomeClassifier.classify(1, output, "XxxReproTest");
        assertEquals(ReproductionTest.OUTCOME_INVALID, c.outcome());
    }

    @Test
    void unrelatedTestFailureIsInvalid() {
        // A failure in a DIFFERENT test class must not count as reproduction.
        String output = """
                [INFO] Tests run: 3, Failures: 1, Errors: 0, Skipped: 0
                [ERROR] com.example.OtherTest.unrelated -- <<< FAILURE!
                org.opentest4j.AssertionFailedError: expected true
                """;
        var c = ReproductionOutcomeClassifier.classify(1, output, "XxxReproTest");
        // The generated test isn't mentioned; be conservative.
        assertEquals(ReproductionTest.OUTCOME_INVALID, c.outcome());
    }

    @Test
    void noTestResultsIsInvalid() {
        var c = ReproductionOutcomeClassifier.classify(1,
                "[ERROR] No tests matching pattern \"XxxReproTest\" were executed", "XxxReproTest");
        assertEquals(ReproductionTest.OUTCOME_INVALID, c.outcome());
    }

    @Test
    void timeoutIsBlocked() {
        var c = ReproductionOutcomeClassifier.classify(124, "Command timed out", "XxxReproTest");
        assertEquals(ReproductionTest.OUTCOME_BLOCKED, c.outcome());
    }

    @Test
    void buildSuccessWithoutTestRunIsInvalid() {
        var c = ReproductionOutcomeClassifier.classify(0,
                "[INFO] Tests run: 0, Failures: 0, Errors: 0\n[INFO] BUILD SUCCESS", "XxxReproTest");
        assertEquals(ReproductionTest.OUTCOME_INVALID, c.outcome());
    }
}
