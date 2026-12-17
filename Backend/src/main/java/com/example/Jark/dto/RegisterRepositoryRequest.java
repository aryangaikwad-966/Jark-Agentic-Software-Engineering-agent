package com.example.Jark.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegisterRepositoryRequest {

    @NotBlank(message = "Repository URL is required")
    private String url;

    @Builder.Default
    private String branch = "main";
}
