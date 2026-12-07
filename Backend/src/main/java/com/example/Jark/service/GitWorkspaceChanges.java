package com.example.Jark.service;

import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashSet;
import java.util.Set;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.Status;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffFormatter;

/**
 * Reports every working-tree change relative to HEAD: unstaged modifications,
 * staged changes, and untracked files. Plain {@code git.diff()} misses staged
 * and untracked files, which previously let out-of-scope edits slip through
 * the verification gates.
 */
public final class GitWorkspaceChanges {

    private GitWorkspaceChanges() {
    }

    /**
     * Returns the set of repository-relative paths changed relative to HEAD.
     */
    public static Set<String> changedFiles(String workspacePath) throws Exception {
        Path workspace = Paths.get(workspacePath).toRealPath();
        try (Git git = Git.open(workspace.toFile())) {
            Set<String> files = new LinkedHashSet<>();
            collectDiffPaths(git.diff().call(), files);
            collectDiffPaths(git.diff().setCached(true).call(), files);
            Status status = git.status().call();
            files.addAll(status.getUntracked());
            return files;
        }
    }

    /**
     * Produces a unified diff of every change relative to HEAD, including
     * untracked files. Stages the working tree first (the remediation
     * workspace is disposable) so new files appear in the diff.
     */
    public static String diffAgainstHead(String workspacePath) throws Exception {
        Path workspace = Paths.get(workspacePath).toRealPath();
        try (Git git = Git.open(workspace.toFile());
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                DiffFormatter formatter = new DiffFormatter(output)) {
            git.add().addFilepattern(".").call();
            formatter.setRepository(git.getRepository());
            for (DiffEntry entry : git.diff().setCached(true).call()) {
                formatter.format(entry);
            }
            formatter.flush();
            return output.toString(java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    private static void collectDiffPaths(Iterable<DiffEntry> entries, Set<String> files) {
        for (DiffEntry entry : entries) {
            if (!DiffEntry.DEV_NULL.equals(entry.getOldPath())) {
                files.add(entry.getOldPath());
            }
            if (!DiffEntry.DEV_NULL.equals(entry.getNewPath())) {
                files.add(entry.getNewPath());
            }
        }
    }
}
