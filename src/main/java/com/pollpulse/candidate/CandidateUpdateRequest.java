package com.pollpulse.candidate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CandidateUpdateRequest(
        @NotBlank
        @Size(max = 2000)
        String manifesto) {
}
