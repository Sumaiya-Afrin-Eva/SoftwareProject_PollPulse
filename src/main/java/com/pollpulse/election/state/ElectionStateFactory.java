package com.pollpulse.election.state;

import java.util.Objects;

import com.pollpulse.election.ElectionStatus;

/**
 * Maps a stored {@link ElectionStatus} to its state object. The states hold no data,
 * so one shared instance per status is enough.
 */
public final class ElectionStateFactory {

    private static final ElectionState DRAFT = new DraftState();
    private static final ElectionState SCHEDULED = new ScheduledState();
    private static final ElectionState OPEN = new OpenState();
    private static final ElectionState CLOSED = new ClosedState();
    private static final ElectionState PUBLISHED = new PublishedState();

    private ElectionStateFactory() {
    }

    public static ElectionState forStatus(ElectionStatus status) {
        Objects.requireNonNull(status, "status must not be null");
        return switch (status) {
            case DRAFT -> DRAFT;
            case SCHEDULED -> SCHEDULED;
            case OPEN -> OPEN;
            case CLOSED -> CLOSED;
            case PUBLISHED -> PUBLISHED;
        };
    }
}
