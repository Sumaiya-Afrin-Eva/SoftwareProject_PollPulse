package com.pollpulse.election;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body for creating or updating a position. {@code maxWinners} may be left out and
 * then defaults to one winner.
 */
public record PositionRequest(
        @NotBlank
        @Size(max = 100)
        String title,
        @Min(1)
        Integer maxWinners) {

    public int maxWinnersOrDefault() {
        return maxWinners == null ? 1 : maxWinners;
    }
}
