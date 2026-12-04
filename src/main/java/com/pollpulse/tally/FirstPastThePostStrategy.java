package com.pollpulse.tally;

import java.util.Comparator;
import java.util.List;

import com.pollpulse.election.Position;

/**
 * The classic rule: the candidates with the most votes win, up to the position's
 * number of seats. A tie is reported when the candidates at the winning cutoff have
 * the same count, because the winner then cannot be decided by votes alone.
 */
public class FirstPastThePostStrategy implements TallyStrategy {

    private static final Comparator<CandidateTally> BY_VOTES_DESC =
            Comparator.comparingLong(CandidateTally::votes)
                    .reversed()
                    .thenComparing(CandidateTally::candidateId);

    @Override
    public TallyResult tally(Position position, List<CandidateTally> counts, long votedCount) {
        List<CandidateTally> ranked = counts.stream()
                .sorted(BY_VOTES_DESC)
                .toList();

        long totalVotes = ranked.stream().mapToLong(CandidateTally::votes).sum();
        int seats = Math.max(0, Math.min(position.getMaxWinners(), ranked.size()));

        // With no votes at all nobody can be declared a winner, so the result stays
        // empty instead of awarding every seat to a candidate with zero votes.
        List<Long> winnerIds = totalVotes == 0
                ? List.of()
                : ranked.stream().limit(seats).map(CandidateTally::candidateId).toList();

        boolean tie = totalVotes > 0
                && seats > 0
                && seats < ranked.size()
                && ranked.get(seats - 1).votes() == ranked.get(seats).votes();

        // Voters who left this position blank are reported, not hidden.
        long skippedVotes = Math.max(0, votedCount - totalVotes);

        return new TallyResult(
                position.getId(),
                position.getTitle(),
                ranked,
                winnerIds,
                tie,
                totalVotes,
                skippedVotes);
    }
}
