package com.pollpulse.election.state;

import java.util.Set;

import com.pollpulse.election.ElectionStatus;
import com.pollpulse.exception.InvalidStateTransitionException;

/**
 * The rules of one election phase.
 *
 * <p>State pattern: each phase (draft, scheduled, open, closed, published) is its own
 * class that answers what is allowed while the election is in that phase and which
 * phase may come next. Services ask the current state instead of switching on the
 * status, so there is no large if/else chain to keep in sync, and adding a rule to a
 * phase only touches that phase's class.
 */
public interface ElectionState {

    ElectionStatus status();

    Set<ElectionStatus> allowedNext();

    default boolean canEdit() {
        return false;
    }

    default boolean canNominate() {
        return false;
    }

    default boolean canVote() {
        return false;
    }

    default boolean canViewResultsAsManager() {
        return false;
    }

    default boolean canViewResultsAsVoter() {
        return false;
    }

    /**
     * Returns the state for {@code next}, or throws when this phase may not move there.
     */
    default ElectionState transitionTo(ElectionStatus next) {
        if (!allowedNext().contains(next)) {
            throw new InvalidStateTransitionException(
                    "Cannot move an election from " + status() + " to " + next);
        }
        return ElectionStateFactory.forStatus(next);
    }
}
