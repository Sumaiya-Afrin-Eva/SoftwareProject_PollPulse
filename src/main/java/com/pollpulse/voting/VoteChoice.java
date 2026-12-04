package com.pollpulse.voting;

/** One position on a ballot and the candidate the voter picked for it. */
public record VoteChoice(Long positionId, Long candidateId) {
}
