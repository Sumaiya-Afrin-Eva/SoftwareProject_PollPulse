package com.pollpulse.tally;

import java.util.List;

import com.pollpulse.election.ElectionStatus;

/** Everything the results page needs about one election. */
public record ElectionResultResponse(
        Long electionId,
        String title,
        ElectionStatus status,
        List<TallyResult> positions,
        long registered,
        long voted) {
}
