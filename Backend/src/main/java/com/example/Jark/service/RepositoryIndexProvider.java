package com.example.Jark.service;

import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.stereotype.Service;

import com.example.Jark.dto.index.RepositoryIndex;
import com.example.Jark.entity.CodeRepository;
import com.example.Jark.exception.ResourceNotFoundException;
import com.example.Jark.repository.CodeRepositoryRepository;

/** Builds an index from the repository-owned workspace for read-only agent tools. */
@Service
public class RepositoryIndexProvider {
    private final CodeRepositoryRepository repositoryRepository;
    private final RepositoryIndexService repositoryIndexService;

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
        return repositoryIndexService.buildIndex(workspace);
    }
}
