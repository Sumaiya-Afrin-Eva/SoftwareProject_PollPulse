package com.pollpulse.candidate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CandidateRequest(
        @NotNull
        Long positionId,
        @NotBlank
        @Size(max = 2000)
        String manifesto) {
}
