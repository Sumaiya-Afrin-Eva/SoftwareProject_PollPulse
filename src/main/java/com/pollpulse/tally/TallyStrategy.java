package com.pollpulse.tally;

import java.util.List;

import com.pollpulse.election.Position;

/**
 * Turns raw candidate counts into a ranked {@link TallyResult}.
 *
 * <p>Strategy pattern: the counting rule is replaceable. A new rule (for example
 * ranked-choice) is a new implementation, and {@link TallyStrategyFactory} decides
 * which one an election uses, so {@link ResultService} never changes.
 */
public interface TallyStrategy {

    TallyResult tally(Position position, List<CandidateTally> counts, long votedCount);
}
