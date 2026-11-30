package com.pollpulse.election.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import com.pollpulse.election.ElectionStatus;
import com.pollpulse.exception.InvalidStateTransitionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ElectionStateTest {

    private static final List<List<ElectionStatus>> VALID_TRANSITIONS = List.of(
            List.of(ElectionStatus.DRAFT, ElectionStatus.SCHEDULED),
            List.of(ElectionStatus.SCHEDULED, ElectionStatus.DRAFT),
            List.of(ElectionStatus.SCHEDULED, ElectionStatus.OPEN),
            List.of(ElectionStatus.OPEN, ElectionStatus.CLOSED),
            List.of(ElectionStatus.CLOSED, ElectionStatus.PUBLISHED));

    static Stream<Arguments> validTransitions() {
        return VALID_TRANSITIONS.stream().map(pair -> Arguments.of(pair.get(0), pair.get(1)));
    }

    static Stream<Arguments> invalidTransitions() {
        return Arrays.stream(ElectionStatus.values())
                .flatMap(from -> Arrays.stream(ElectionStatus.values())
                        .filter(to -> !VALID_TRANSITIONS.contains(List.of(from, to)))
                        .map(to -> Arguments.of(from, to)));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("validTransitions")
    void shouldMoveToNextState_whenTransitionIsAllowed(ElectionStatus from, ElectionStatus to) {
        ElectionState next = ElectionStateFactory.forStatus(from).transitionTo(to);

        assertEquals(to, next.status());
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("invalidTransitions")
    void shouldThrow_whenTransitionIsNotAllowed(ElectionStatus from, ElectionStatus to) {
        ElectionState current = ElectionStateFactory.forStatus(from);

        assertThrows(InvalidStateTransitionException.class, () -> current.transitionTo(to));
    }

    @Test
    void shouldAllowVoting_onlyWhenOpen() {
        for (ElectionStatus status : ElectionStatus.values()) {
            assertEquals(status == ElectionStatus.OPEN,
                    ElectionStateFactory.forStatus(status).canVote(),
                    "canVote for " + status);
        }
    }
}
