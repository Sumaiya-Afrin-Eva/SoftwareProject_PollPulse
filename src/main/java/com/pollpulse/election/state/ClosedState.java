package com.pollpulse.election.state;

import java.util.Set;

import com.pollpulse.election.ElectionStatus;

/** Voting has ended; managers can review the results before publishing them. */
public final class ClosedState implements ElectionState {

    @Override
    public ElectionStatus status() {
        return ElectionStatus.CLOSED;
    }

    @Override
    public Set<ElectionStatus> allowedNext() {
        return Set.of(ElectionStatus.PUBLISHED);
    }

    @Override
    public boolean canViewResultsAsManager() {
        return true;
    }
}
