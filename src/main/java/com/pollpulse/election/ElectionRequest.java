package com.pollpulse.election;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body for creating or updating an election. A blank eligibility field means
 * everyone is eligible for that rule.
 */
public record ElectionRequest(
        @NotBlank
        @Size(max = 150)
        String title,
        String description,
        @NotNull
        LocalDateTime startTime,
        @NotNull
        LocalDateTime endTime,
        BallotType ballotType,
        @Size(max = 100)
        String eligibleDepartment,
        @Size(max = 100)
        String eligibleBatch,
        @Size(max = 100)
        String eligibleHall) {

    public BallotType ballotTypeOrDefault() {
        return ballotType == null ? BallotType.SINGLE_CHOICE : ballotType;
    }
}
