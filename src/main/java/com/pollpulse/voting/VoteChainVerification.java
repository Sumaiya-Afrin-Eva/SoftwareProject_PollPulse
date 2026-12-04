package com.pollpulse.voting;

/** Result of recomputing an election's vote chain from its genesis hash. */
public record VoteChainVerification(boolean valid, Long firstBrokenVoteId, int checkedCount) {
}
