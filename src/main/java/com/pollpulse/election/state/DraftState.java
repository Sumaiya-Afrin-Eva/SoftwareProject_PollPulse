package com.pollpulse.election.state;

import java.util.Set;

import com.pollpulse.election.ElectionStatus;

/** Being prepared: details and positions can change and nominations are accepted. */
public final class DraftState implements ElectionState {

    @Override
    public ElectionStatus status() {
        return ElectionStatus.DRAFT;
    }

    @Override
    public Set<ElectionStatus> allowedNext() {
        return Set.of(ElectionStatus.SCHEDULED);
    }

    @Override
    public boolean canEdit() {
        return true;
    }

    @Override
    public boolean canNominate() {
        return true;
    }
}
