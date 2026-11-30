package com.pollpulse.election.state;

import java.util.Set;

import com.pollpulse.election.ElectionStatus;

/** Announced and waiting for its start time; nominations are still accepted. */
public final class ScheduledState implements ElectionState {

    @Override
    public ElectionStatus status() {
        return ElectionStatus.SCHEDULED;
    }

    @Override
    public Set<ElectionStatus> allowedNext() {
        return Set.of(ElectionStatus.DRAFT, ElectionStatus.OPEN);
    }

    @Override
    public boolean canNominate() {
        return true;
    }
}
