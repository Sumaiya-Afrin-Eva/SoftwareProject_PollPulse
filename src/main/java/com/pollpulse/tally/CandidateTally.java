package com.pollpulse.tally;

/** One candidate's share of the votes cast for a position. */
public record CandidateTally(Long candidateId, String candidateName, long votes, double percentage) {
}
