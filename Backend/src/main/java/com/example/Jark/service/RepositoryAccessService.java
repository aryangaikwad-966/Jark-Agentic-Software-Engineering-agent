package com.example.Jark.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import com.example.Jark.entity.CodeRepository;
import com.example.Jark.exception.ResourceNotFoundException;
import com.example.Jark.repository.CodeRepositoryRepository;
import com.example.Jark.security.AuthenticatedUser;

/** Resolves repositories without leaking resources across authenticated users. */
@Service
public class RepositoryAccessService {
    private final CodeRepositoryRepository codeRepositoryRepository;

    public RepositoryAccessService(CodeRepositoryRepository codeRepositoryRepository) {
        this.codeRepositoryRepository = codeRepositoryRepository;
    }

    public CodeRepository requireOwnedRepository(Long repositoryId, AuthenticatedUser authenticatedUser) {
        if (authenticatedUser == null) {
            throw new AccessDeniedException("Authentication is required");
        }
        CodeRepository repository = codeRepositoryRepository.findById(repositoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Repository", repositoryId));
        if (repository.getUser() == null || !authenticatedUser.id().equals(repository.getUser().getId())) {
            throw new ResourceNotFoundException("Repository", repositoryId);
        }
        return repository;
    }
}
