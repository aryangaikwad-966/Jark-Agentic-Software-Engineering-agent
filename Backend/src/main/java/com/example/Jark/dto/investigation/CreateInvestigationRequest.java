package com.example.Jark.dto.investigation;

import jakarta.validation.constraints.NotBlank;

/** Browser request to start an evidence-backed investigation. */
public record CreateInvestigationRequest(@NotBlank(message = "Request is required") String request) {
}
