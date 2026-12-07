package com.example.Jark.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GitWorkspaceChangesTest {

    @TempDir
    Path workspace;

    @Test
    void detectsUnstagedStagedAndUntrackedChanges() throws Exception {
        try (Git git = Git.init().setDirectory(workspace.toFile()).call()) {
            Path tracked = workspace.resolve("Tracked.java");
            Files.writeString(tracked, "class Tracked {}\n");
            git.add().addFilepattern(".").call();
            git.commit().setMessage("init").call();

            // Unstaged modification
            Files.writeString(tracked, "class Tracked { void m() {} }\n");
            // Staged modification on a second file
            Path staged = workspace.resolve("Staged.java");
            Files.writeString(staged, "class Staged {}\n");
            git.add().addFilepattern("Staged.java").call();
            Files.writeString(staged, "class Staged { int x; }\n");
            // Untracked file
            Files.writeString(workspace.resolve("New.java"), "class New {}\n");

            Set<String> changed = GitWorkspaceChanges.changedFiles(workspace.toString());

            assertTrue(changed.contains("Tracked.java"), "unstaged change must be detected");
            assertTrue(changed.contains("Staged.java"), "staged change must be detected");
            assertTrue(changed.contains("New.java"), "untracked file must be detected");
        }
    }

    @Test
    void diffAgainstHeadIncludesUntrackedFiles() throws Exception {
        try (Git git = Git.init().setDirectory(workspace.toFile()).call()) {
            Path tracked = workspace.resolve("Tracked.java");
            Files.writeString(tracked, "class Tracked {}\n");
            git.add().addFilepattern(".").call();
            git.commit().setMessage("init").call();

            Files.writeString(tracked, "class Tracked { void m() {} }\n");
            Files.writeString(workspace.resolve("New.java"), "class New {}\n");

            String diff = GitWorkspaceChanges.diffAgainstHead(workspace.toString());

            assertTrue(diff.contains("Tracked.java"), "modified file missing from diff");
            assertTrue(diff.contains("New.java"), "untracked file missing from diff");
        }
    }

    @Test
    void cleanWorkspaceReportsNoChanges() throws Exception {
        try (Git git = Git.init().setDirectory(workspace.toFile()).call()) {
            Files.writeString(workspace.resolve("A.java"), "class A {}\n");
            git.add().addFilepattern(".").call();
            git.commit().setMessage("init").call();

            assertEquals(Set.of(), GitWorkspaceChanges.changedFiles(workspace.toString()));
        }
    }
}
