package com.example.Jark.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.example.Jark.dto.index.RepositoryIndex;
import com.example.Jark.entity.CodeRepository;
import com.example.Jark.exception.ResourceNotFoundException;
import com.example.Jark.repository.CodeRepositoryRepository;

/**
 * Builds an index from the repository-owned workspace for read-only agent tools.
 * Indexes are cached per repository and invalidated whenever the workspace
 * fingerprint (file count + newest modification time) changes, so agent tool
 * calls do not rebuild the AST/graph index on every invocation while stale
 * evidence can never be served after the repository content changes.
 */
@Service
public class RepositoryIndexProvider {
    private final CodeRepositoryRepository repositoryRepository;
    private final RepositoryIndexService repositoryIndexService;
    private final ConcurrentHashMap<Long, CacheEntry> cache = new ConcurrentHashMap<>();

    public RepositoryIndexProvider(CodeRepositoryRepository repositoryRepository,
            RepositoryIndexService repositoryIndexService) {
        this.repositoryRepository = repositoryRepository;
        this.repositoryIndexService = repositoryIndexService;
    }

    public RepositoryIndex load(Long repositoryId) {
        CodeRepository repository = repositoryRepository.findById(repositoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Repository", repositoryId));
        if (repository.getLocalPath() == null || repository.getLocalPath().isBlank()) {
            throw new IllegalStateException("Repository workspace is not available");
        }
        Path workspace = Path.of(repository.getLocalPath()).toAbsolutePath().normalize();
        if (!Files.isDirectory(workspace)) {
            throw new IllegalStateException("Repository workspace is not available");
        }

        WorkspaceFingerprint fingerprint = fingerprint(workspace);
        CacheEntry cached = cache.get(repositoryId);
        if (cached != null && cached.fingerprint.equals(fingerprint)) {
            return cached.index;
        }

        RepositoryIndex index = repositoryIndexService.buildIndex(workspace);
        cache.put(repositoryId, new CacheEntry(fingerprint, index));
        return index;
    }

    /** Drops the cached index, e.g. after a remediation mutates the workspace. */
    public void invalidate(Long repositoryId) {
        cache.remove(repositoryId);
    }

    private WorkspaceFingerprint fingerprint(Path workspace) {
        long[] state = {0L, 0L};
        try (var stream = Files.walk(workspace)) {
            stream.filter(Files::isRegularFile)
                    .forEach(file -> {
                        try {
                            state[0]++;
                            state[1] = Math.max(state[1], Files.getLastModifiedTime(file).toMillis());
                        } catch (IOException ignored) {
                            // A file that cannot be stat'ed still counts toward the fingerprint.
                        }
                    });
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to fingerprint repository workspace", e);
        }
        return new WorkspaceFingerprint(state[0], state[1]);
    }

    private record WorkspaceFingerprint(long fileCount, long newestModifiedMillis) {
    }

    private record CacheEntry(WorkspaceFingerprint fingerprint, RepositoryIndex index) {
    }
}
