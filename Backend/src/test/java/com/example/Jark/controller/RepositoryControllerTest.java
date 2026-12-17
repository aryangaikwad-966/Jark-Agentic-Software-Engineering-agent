package com.example.Jark.controller;

import com.example.Jark.dto.RegisterRepositoryRequest;
import com.example.Jark.dto.RepositoryResponse;
import com.example.Jark.security.AuthenticatedUser;
import com.example.Jark.security.JwtService;
import com.example.Jark.service.ExecutionEventService;
import com.example.Jark.service.RepositoryAccessService;
import com.example.Jark.service.RepositoryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
// Exclude Security for these basic web tests since it's permit-all currently anyway
@WebMvcTest(controllers = RepositoryController.class, excludeAutoConfiguration = SecurityAutoConfiguration.class)
class RepositoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private RepositoryService repositoryService;

    @MockBean
    private RepositoryAccessService repositoryAccessService;

    @MockBean
    private ExecutionEventService executionEventService;

    @MockBean
    private JwtService jwtService;

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registerRepository_ValidRequest_ShouldReturnCreated() throws Exception {
        authenticateAs(1L);
        RepositoryResponse mockResponse = RepositoryResponse.builder()
                .id(1L)
                .userId(1L)
                .name("spring-petclinic")
                .url("https://github.com/spring-projects/spring-petclinic.git")
                .status("READY")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        when(repositoryService.registerRepository(any(RegisterRepositoryRequest.class), eq(1L)))
                .thenReturn(mockResponse);

        mockMvc.perform(post("/api/v1/repositories")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"url":"https://github.com/spring-projects/spring-petclinic.git",
                         "branch":"main","userId":999}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("spring-petclinic"))
                .andExpect(jsonPath("$.data.status").value("READY"));

        org.mockito.Mockito.verify(repositoryService)
                .registerRepository(any(RegisterRepositoryRequest.class), eq(1L));
    }

    @Test
    void registerRepository_InvalidUrl_ShouldReturnBadRequest() throws Exception {
        authenticateAs(1L);
        mockMvc.perform(post("/api/v1/repositories")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"\",\"branch\":\"main\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors[0].field").value("url"));
    }

    private void authenticateAs(Long userId) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(userId, "test-user"), null));
        SecurityContextHolder.setContext(context);
    }
}
