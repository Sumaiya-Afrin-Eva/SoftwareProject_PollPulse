package com.pollpulse.election;

import com.pollpulse.user.User;
import org.springframework.stereotype.Service;

/**
 * Decides whether a user may take part in an election. Each rule that is set
 * (department, batch, hall) must match the user's profile; an empty rule lets
 * everyone through.
 */
@Service
public class EligibilityService {

    public boolean isEligible(User user, Election election) {
        return matches(election.getEligibleDepartment(), user.getDepartment())
                && matches(election.getEligibleBatch(), user.getBatch())
                && matches(election.getEligibleHall(), user.getHall());
    }

    private static boolean matches(String rule, String value) {
        if (rule == null || rule.isBlank()) {
            return true;
        }
        return value != null && rule.trim().equalsIgnoreCase(value.trim());
    }
}
