package com.example.Jark.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.URI;
import java.net.URL;
import java.util.List;

import org.junit.jupiter.api.Test;

class RepositoryUrlValidatorTest {

    @Test
    void acceptsHttpsUrlsOnSupportedPublicGitHosts() {
        URI uri = RepositoryUrlValidator.validateRepositoryUrl(
                "https://github.com/spring-projects/spring-petclinic.git");

        assertEquals("github.com", uri.getHost());
    }

    @Test
    void rejectsUnsafeSchemesCredentialsAndUnapprovedHosts() {
        List<String> unsafeUrls = List.of(
                "http://github.com/org/repo.git",
                "file:///tmp/repo.git",
                "ssh://github.com/org/repo.git",
                "git@github.com:org/repo.git",
                "https://token@github.com/org/repo.git",
                "https://github.com/org/repo.git?token=secret",
                "https://github.com.evil.example/org/repo.git",
                "https://localhost/org/repo.git",
                "https://127.0.0.1/org/repo.git",
                "https://[::1]/org/repo.git",
                "https://10.0.0.1/org/repo.git",
                "https://github.com:8443/org/repo.git");

        for (String url : unsafeUrls) {
            assertThrows(IllegalArgumentException.class,
                    () -> RepositoryUrlValidator.validateRepositoryUrl(url), url);
        }
    }

    @Test
    void rejectsRedirectTargetsOutsideSupportedHttpsHosts() throws Exception {
        assertThrows(java.io.IOException.class,
                () -> RepositoryUrlValidator.validateTransportUrl(new URL("http://127.0.0.1/repo.git")));
        assertThrows(java.io.IOException.class,
                () -> RepositoryUrlValidator.validateTransportUrl(new URL("https://169.254.169.254/metadata")));
        assertDoesNotThrow(() ->
                RepositoryUrlValidator.validateTransportUrl(
                        new URL("https://github.com/org/repo.git/info/refs?service=git-upload-pack")));
    }
}
