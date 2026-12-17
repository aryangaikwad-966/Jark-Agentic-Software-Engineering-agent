package com.example.Jark.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.util.FileSystemUtils;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.*;

class GitServiceTest {

    private GitService gitService;
    private Path tempWorkspace;

    @BeforeEach
    void setUp() throws IOException {
        gitService = new GitService();
        tempWorkspace = Files.createTempDirectory("git_test");
    }

    @AfterEach
    void tearDown() throws IOException {
        FileSystemUtils.deleteRecursively(tempWorkspace);
    }

    @Test
    void isValidGitRepository_WithGitFolder_ShouldReturnTrue() throws IOException {
        Files.createDirectories(tempWorkspace.resolve(".git"));
        
        assertTrue(gitService.isValidGitRepository(tempWorkspace));
    }

    @Test
    void isValidGitRepository_WithoutGitFolder_ShouldReturnFalse() {
        assertFalse(gitService.isValidGitRepository(tempWorkspace));
    }

    @Test
    void cloneRepositoryRejectsCredentialUrlsWithoutLoggingCredentials() {
        Logger logger = (Logger) LoggerFactory.getLogger(GitService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        String credentialUrl = "https://secret-token@github.com/org/repo.git";

        try {
            assertThrows(IllegalArgumentException.class,
                    () -> gitService.cloneRepository(credentialUrl, "main", tempWorkspace.resolve("clone")));
            assertTrue(appender.list.stream()
                    .noneMatch(event -> event.getFormattedMessage().contains("secret-token")));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
