package com.pollpulse.tally;

/** Registered and voted counts for one department or batch. */
public record TurnoutGroup(long registered, long voted) {
}
