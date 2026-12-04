package com.pollpulse.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import com.pollpulse.election.Election;
import com.pollpulse.election.Position;
import org.junit.jupiter.api.Test;

class TallyStrategyTest {

    private final TallyStrategy strategy = new FirstPastThePostStrategy();

    @Test
    void shouldPickTheCandidateWithMostVotes() {
        List<CandidateTally> counts = List.of(
                tally(2L, "Bob", 4, 40.0),
                tally(1L, "Alice", 6, 60.0));

        TallyResult result = strategy.tally(position(1), counts, 10);
        
        assertEquals(List.of(2L), result.winnerIds());
        assertEquals(List.of(1L, 2L), result.candidates().stream()
                .map(CandidateTally::candidateId)
                .toList());
        assertFalse(result.tie());
        assertEquals(10, result.totalVotes());
        assertEquals(0, result.skippedVotes());
    }

    @Test
    void shouldReportATie_whenCandidatesAtTheCutoffHaveTheSameVotes() {
        List<CandidateTally> counts = List.of(
                tally(1L, "Alice", 5, 41.67),
                tally(2L, "Bob", 5, 41.67),
                tally(3L, "Carol", 2, 16.66));

        TallyResult result = strategy.tally(position(1), counts, 12);

        assertTrue(result.tie());
        assertEquals(List.of(1L), result.winnerIds());
    }

    @Test
    void shouldPickTheTopTwo_whenThePositionHasTwoSeats() {
        List<CandidateTally> counts = List.of(
                tally(3L, "Carol", 3, 25.0),
                tally(1L, "Alice", 5, 41.67),
                tally(2L, "Bob", 4, 33.33));

        TallyResult result = strategy.tally(position(2), counts, 12);

        assertEquals(List.of(1L, 2L), result.winnerIds());
        assertFalse(result.tie());
    }

    @Test
    void shouldReturnNoWinner_whenNobodyVoted() {
        List<CandidateTally> counts = List.of(
                tally(1L, "Alice", 0, 0),
                tally(2L, "Bob", 0, 0));

        TallyResult result = strategy.tally(position(1), counts, 0);

        assertEquals(0, result.totalVotes());
        assertTrue(result.winnerIds().isEmpty());
        assertFalse(result.tie());
        assertEquals(0, result.skippedVotes());
    }

    private static Position position(int maxWinners) {
        Election election = new Election(
                "Results 2099", null,
                LocalDateTime.of(2099, 5, 1, 9, 0), LocalDateTime.of(2099, 5, 1, 17, 0), null);
        return new Position(election, "President", maxWinners);
    }

    private static CandidateTally tally(long candidateId, String name, long votes, double percentage) {
        return new CandidateTally(candidateId, name, votes, percentage);
    }
}
