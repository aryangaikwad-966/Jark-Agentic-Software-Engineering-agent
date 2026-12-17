package com.example.Jark.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspacePathGuardTest {

    @TempDir
    Path tempDir;

    @Test
    void resolvesExistingFilesInsideWorkspace() throws Exception {
        Path workspace = Files.createDirectory(tempDir.resolve("workspace"));
        Path file = Files.createFile(workspace.resolve("Example.java"));

        assertEquals(file.toRealPath(), WorkspacePathGuard.resolveExistingFile(workspace, "Example.java"));
    }

    @Test
    void rejectsTraversalAndAbsolutePaths() throws Exception {
        Path workspace = Files.createDirectory(tempDir.resolve("workspace"));
        Path outside = Files.createFile(tempDir.resolve("outside.java"));

        assertThrows(SecurityException.class,
                () -> WorkspacePathGuard.resolveExistingFile(workspace, "../outside.java"));
        assertThrows(SecurityException.class,
                () -> WorkspacePathGuard.resolveExistingFile(workspace, outside.toString()));
    }

    @Test
    void rejectsSymlinksThatResolveOutsideWorkspace() throws Exception {
        Path workspace = Files.createDirectory(tempDir.resolve("workspace"));
        Path outside = Files.createFile(tempDir.resolve("outside.java"));
        Files.createSymbolicLink(workspace.resolve("linked.java"), outside);

        assertThrows(SecurityException.class,
                () -> WorkspacePathGuard.resolveExistingFile(workspace, "linked.java"));
    }
}
