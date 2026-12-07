package com.example.Jark.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

class AstAnnotationOperationsTest {

    @TempDir
    Path dir;

    private Path javaFile(String content) throws Exception {
        Path file = dir.resolve("Sample.java");
        Files.writeString(file, content);
        return file;
    }

    private ArrayNode ops(ObjectMapper mapper, String method, String annotation) {
        ArrayNode ops = mapper.createArrayNode();
        ObjectNode op = ops.addObject();
        op.put("type", "ADD_METHOD_ANNOTATION");
        op.put("method", method);
        op.put("annotation", annotation);
        return ops;
    }

    @Test
    void addsTransactionalAnnotationAndImport() throws Exception {
        Path file = javaFile("""
                package com.example;
                public class Sample {
                    public void saveOrder() { }
                }
                """);
        AstAnnotationOperations.apply(file, ops(new ObjectMapper(), "saveOrder", "Transactional"));
        String source = Files.readString(file);
        assertTrue(source.contains("@Transactional"));
        assertTrue(source.contains("org.springframework.transaction.annotation.Transactional"));
    }

    @Test
    void addsPreAuthorizeWithRoleArgument() throws Exception {
        Path file = javaFile("""
                package com.example;
                public class Sample {
                    public void deleteUser() { }
                }
                """);
        AstAnnotationOperations.apply(file,
                ops(new ObjectMapper(), "deleteUser", "PreAuthorize(\"hasRole('ADMIN')\")"));
        String source = Files.readString(file);
        assertTrue(source.contains("@PreAuthorize(\"hasRole('ADMIN')\")"));
    }

    @Test
    void rejectsNonAllowlistedAnnotation() {
        assertThrows(IllegalStateException.class, () -> AstAnnotationOperations.apply(
                javaFile("class A { void m() {} }"),
                ops(new ObjectMapper(), "m", "SuppressWarnings(\"x\")")));
    }

    @Test
    void rejectsInjectionViaAnnotationArguments() {
        assertThrows(IllegalStateException.class, () -> AstAnnotationOperations.apply(
                javaFile("class A { void m() {} }"),
                ops(new ObjectMapper(), "m", "Transactional(readOnly = true); System.exit(0);//")));
    }

    @Test
    void rejectsUnknownOperationType() {
        ObjectMapper mapper = new ObjectMapper();
        ArrayNode ops = mapper.createArrayNode();
        ObjectNode op = ops.addObject();
        op.put("type", "RUN_SHELL_COMMAND");
        assertThrows(IllegalStateException.class,
                () -> AstAnnotationOperations.apply(javaFile("class A {}"), ops));
    }

    @Test
    void isIdempotentWhenAnnotationAlreadyPresent() {
        // Second application produces no change -> IllegalStateException, not duplicate annotation
        Path file;
        try {
            file = javaFile("""
                    package com.example;
                    import org.springframework.transaction.annotation.Transactional;
                    public class Sample {
                        @Transactional
                        public void save() { }
                    }
                    """);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        assertThrows(IllegalStateException.class, () -> AstAnnotationOperations.apply(
                file, ops(new ObjectMapper(), "save", "Transactional")));
    }
}
