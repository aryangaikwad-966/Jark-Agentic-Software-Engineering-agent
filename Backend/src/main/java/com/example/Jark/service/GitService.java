package com.example.Jark.service;

import com.example.Jark.exception.RepositoryIngestionException;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.transport.HttpTransport;
import org.eclipse.jgit.transport.TransportHttp;
import org.eclipse.jgit.transport.http.HttpConnectionFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.nio.file.Path;

@Slf4j
@Service
public class GitService {

    /**
     * Clones a remote git repository to the specified local path.
     *
     * @param url The remote Git repository URL
     * @param branch The branch to checkout
     * @param targetDir The local directory to clone into
     * @throws RepositoryIngestionException if cloning fails
     */
    public void cloneRepository(String url, String branch, Path targetDir) {
        URI repositoryUri = RepositoryUrlValidator.validateRepositoryUrl(url);
        log.info("Cloning repository from host {} (branch: {}) into {}", repositoryUri.getHost(), branch, targetDir);

        try (Git git = Git.cloneRepository()
                .setURI(repositoryUri.toASCIIString())
                .setDirectory(targetDir.toFile())
                .setBranch(branch)
                .setCloneAllBranches(false)
                .setTimeout(30)
                .setTransportConfigCallback(transport -> {
                    if (!(transport instanceof TransportHttp httpTransport)) {
                        throw new IllegalArgumentException("Only HTTPS Git transports are allowed.");
                    }
                    HttpConnectionFactory delegate = HttpTransport.getConnectionFactory();
                    httpTransport.setHttpConnectionFactory(new HttpConnectionFactory() {
                        @Override
                        public org.eclipse.jgit.transport.http.HttpConnection create(java.net.URL target)
                                throws java.io.IOException {
                            RepositoryUrlValidator.validateTransportUrl(target);
                            return delegate.create(target);
                        }

                        @Override
                        public org.eclipse.jgit.transport.http.HttpConnection create(
                                java.net.URL target, java.net.Proxy proxy) throws java.io.IOException {
                            RepositoryUrlValidator.validateTransportUrl(target);
                            return delegate.create(target, proxy);
                        }
                    });
                })
                .call()) {
            
            log.info("Successfully cloned repository");
            
        } catch (GitAPIException e) {
            log.error("Git clone failed for host {} ({})",
                    repositoryUri.getHost(), e.getClass().getSimpleName());
            throw new RepositoryIngestionException("Git clone failed for host " + repositoryUri.getHost(), e);
        }
    }
    
    /**
     * Checks if a repository directory is a valid git repository.
     */
    public boolean isValidGitRepository(Path repoDir) {
        return repoDir != null && repoDir.resolve(".git").toFile().exists();
    }
}
