package com.example.Jark.service.reproduction;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class GeneratedTestValidatorTest {

    private GeneratedTestSpec spec(String path, String source) {
        return new GeneratedTestSpec(path, "com.example.test", "XxxReproTest",
                "expected behavior", source);
    }

    private static final String VALID = """
            package com.example.test;
            import org.junit.jupiter.api.Test;
            import static org.junit.jupiter.api.Assertions.assertEquals;
            class XxxReproTest {
                @Test
                void deleteUserRequiresAdmin() {
                    assertEquals(403, status);
                }
            }
            """;

    @Test
    void acceptsValidJUnitTest() {
        assertNull(GeneratedTestValidator.validate(spec("src/test/java/com/example/XxxReproTest.java", VALID)));
    }

    @Test
    void rejectsPathOutsideTestTree() {
        assertNotNull(GeneratedTestValidator.validate(
                spec("src/main/java/XxxReproTest.java", VALID)));
    }

    @Test
    void rejectsPathTraversal() {
        assertNotNull(GeneratedTestValidator.validate(
                spec("src/test/java/../../etc/XxxReproTest.java", VALID)));
    }

    @Test
    void rejectsNonTestFilename() {
        assertNotNull(GeneratedTestValidator.validate(
                spec("src/test/java/com/example/Helper.java", VALID)));
    }

    @Test
    void rejectsMissingTestAnnotation() {
        assertNotNull(GeneratedTestValidator.validate(
                spec("src/test/java/com/example/XxxReproTest.java",
                        "package com.example; class XxxReproTest { void m() {} }")));
    }

    @Test
    void rejectsSystemExit() {
        assertNotNull(GeneratedTestValidator.validate(spec(
                "src/test/java/com/example/XxxReproTest.java",
                VALID + "// System.exit(0)")));
    }

    @Test
    void rejectsDisabledTest() {
        assertNotNull(GeneratedTestValidator.validate(spec(
                "src/test/java/com/example/XxxReproTest.java",
                VALID.replace("@Test", "@Disabled @Test"))));
    }

    @Test
    void rejectsTestWithoutAssertions() {
        assertNotNull(GeneratedTestValidator.validate(spec(
                "src/test/java/com/example/XxxReproTest.java",
                """
                package com.example;
                import org.junit.jupiter.api.Test;
                class XxxReproTest {
                    @Test
                    void m() { System.out.println("hi"); }
                }
                """)));
    }
}
