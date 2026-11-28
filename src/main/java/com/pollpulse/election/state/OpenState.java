package com.pollpulse.election.state;

import java.util.Set;

import com.pollpulse.election.ElectionStatus;

/** Voting is in progress. */
public final class OpenState implements ElectionState {

    @Override
    public ElectionStatus status() {
        return ElectionStatus.OPEN;
    }

    @Override
    public Set<ElectionStatus> allowedNext() {
        return Set.of(ElectionStatus.CLOSED);
    }

    @Override
    public boolean canVote() {
        return true;
    }
}
