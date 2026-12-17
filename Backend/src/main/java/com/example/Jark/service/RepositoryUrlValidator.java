package com.example.Jark.service;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

/**
 * Restricts repository clones to public HTTPS Git hosting providers.
 */
public final class RepositoryUrlValidator {

    private static final Set<String> ALLOWED_HOSTS = Set.of(
            "github.com",
            "gitlab.com",
            "bitbucket.org",
            "codeberg.org");

    private RepositoryUrlValidator() {
    }

    public static URI validateRepositoryUrl(String repositoryUrl) {
        if (repositoryUrl == null || repositoryUrl.isBlank()) {
            throw new IllegalArgumentException("Repository URL is required.");
        }

        URI uri;
        try {
            uri = new URI(repositoryUrl.trim());
        } catch (URISyntaxException exception) {
            throw new IllegalArgumentException("Repository URL must be a valid public HTTPS Git URL.");
        }

        validateTransportUri(uri, true);
        String path = uri.getPath();
        if (path == null || !path.endsWith(".git") || path.indexOf('\\') >= 0
                || Arrays.stream(path.split("/"))
                        .anyMatch(segment -> segment.equals(".") || segment.equals(".."))) {
            throw new IllegalArgumentException("Repository URL must identify a public Git repository.");
        }

        long pathSegments = Arrays.stream(path.split("/")).filter(segment -> !segment.isBlank()).count();
        if (pathSegments < 2) {
            throw new IllegalArgumentException("Repository URL must identify a public Git repository.");
        }
        return uri.normalize();
    }

    /**
     * Revalidates every HTTP transport URL, including redirects, before JGit connects.
     */
    public static void validateTransportUrl(URL url) throws IOException {
        try {
            validateTransportUri(url.toURI(), false);
        } catch (URISyntaxException | IllegalArgumentException exception) {
            throw new IOException("Git transport target is not allowed.");
        }
    }

    private static void validateTransportUri(URI uri, boolean rejectQuery) {
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme == null || !"https".equalsIgnoreCase(scheme)
                || uri.getRawUserInfo() != null
                || (rejectQuery && uri.getRawQuery() != null)
                || uri.getRawFragment() != null
                || host == null
                || host.endsWith(".")
                || (uri.getPort() != -1 && uri.getPort() != 443)
                || !ALLOWED_HOSTS.contains(host.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Repository URL host or transport is not allowed.");
        }
    }
}
