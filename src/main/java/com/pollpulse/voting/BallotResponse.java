package com.pollpulse.voting;

import java.util.List;

/** The ballot a voter is allowed to fill in: approved candidates only, never choices. */
public record BallotResponse(
        Long electionId,
        String title,
        List<BallotPosition> positions) {

    public record BallotPosition(Long id, String title, List<BallotCandidate> candidates) {
    }

    public record BallotCandidate(Long id, String name, String manifesto) {
    }
}
