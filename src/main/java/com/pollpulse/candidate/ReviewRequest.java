package com.pollpulse.candidate;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A commissioner's decision on a nomination. Only APPROVED and REJECTED are accepted
 * (checked by the service), and a rejection must explain itself in {@code remarks}.
 */
public record ReviewRequest(
        @NotNull
        CandidateStatus status,
        @Size(max = 500)
        String remarks) {
}
