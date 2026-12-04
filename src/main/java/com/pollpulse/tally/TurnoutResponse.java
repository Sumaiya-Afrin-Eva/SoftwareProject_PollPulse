package com.pollpulse.tally;

import java.util.Map;

/** How much of the electorate has voted, overall and by department and batch. */
public record TurnoutResponse(
        long registered,
        long voted,
        double percentage,
        Map<String, TurnoutGroup> byDepartment,
        Map<String, TurnoutGroup> byBatch) {
}
