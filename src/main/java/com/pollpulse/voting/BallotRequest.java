package com.pollpulse.voting;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

/** What the browser posts to cast a ballot: the one-time token plus the picks. */
public record BallotRequest(
        @NotBlank String token,
        @NotEmpty List<VoteChoice> choices) {
}
