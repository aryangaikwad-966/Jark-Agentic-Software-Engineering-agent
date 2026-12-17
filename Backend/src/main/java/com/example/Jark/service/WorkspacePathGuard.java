package com.example.Jark.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/**
 * Resolves existing workspace paths while rejecting traversal and symlink escapes.
 */
public final class WorkspacePathGuard {

    private WorkspacePathGuard() {
    }

    public static Path resolveExistingFile(Path workspacePath, String relativePath) throws IOException {
        Path resolved = resolveExistingPath(workspacePath, relativePath);
        if (!Files.isRegularFile(resolved, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalArgumentException("Workspace path is not a regular file.");
        }
        return resolved;
    }

    public static Path resolveExistingDirectory(Path workspacePath, String relativePath) throws IOException {
        Path resolved = resolveExistingPath(workspacePath, relativePath);
        if (!Files.isDirectory(resolved, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalArgumentException("Workspace path is not a directory.");
        }
        return resolved;
    }

    private static Path resolveExistingPath(Path workspacePath, String relativePath) throws IOException {
        if (workspacePath == null || relativePath == null || relativePath.isBlank()
                || relativePath.indexOf('\\') >= 0) {
            throw new IllegalArgumentException("A valid relative workspace path is required.");
        }

        Path relative = Path.of(relativePath);
        if (relative.isAbsolute()) {
            throw new SecurityException("Absolute paths are not allowed.");
        }

        Path workspaceRoot = workspacePath.toRealPath();
        Path candidate = workspaceRoot.resolve(relative).normalize();
        if (!candidate.startsWith(workspaceRoot)) {
            throw new SecurityException("Path is outside the workspace.");
        }

        Path resolved = candidate.toRealPath();
        if (!resolved.startsWith(workspaceRoot)) {
            throw new SecurityException("Path is outside the workspace.");
        }
        return resolved;
    }
}
