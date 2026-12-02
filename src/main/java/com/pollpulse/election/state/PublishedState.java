package com.pollpulse.election.state;

import java.util.Set;

import com.pollpulse.election.ElectionStatus;

/** Final phase: results are visible to everyone and nothing can change. */
public final class PublishedState implements ElectionState {

    @Override
    public ElectionStatus status() {
        return ElectionStatus.PUBLISHED;
    }

    @Override
    public Set<ElectionStatus> allowedNext() {
        return Set.of();
    }

    @Override
    public boolean canViewResultsAsManager() {
        return true;
    }

    @Override
    public boolean canViewResultsAsVoter() {
        return true;
    }
}
