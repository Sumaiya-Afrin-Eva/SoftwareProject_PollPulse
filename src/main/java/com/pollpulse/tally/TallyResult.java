package com.pollpulse.tally;

import java.util.List;

/**
 * The counted outcome of one position: candidates from most to least votes, the
 * winners chosen by the tally strategy, and how many voters skipped the position.
 */
public record TallyResult(
        Long positionId,
        String positionTitle,
        List<CandidateTally> candidates,
        List<Long> winnerIds,
        boolean tie,
        long totalVotes,
        long skippedVotes) {
}
