package com.pollpulse.election;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;

import com.pollpulse.user.User;
import org.junit.jupiter.api.Test;

class EligibilityServiceTest {

    private static final LocalDateTime START = LocalDateTime.of(2030, 1, 10, 9, 0);

    private final EligibilityService eligibilityService = new EligibilityService();

    @Test
    void shouldBeEligible_whenElectionHasNoRules() {
        Election election = new Election("Open Election", null, START, START.plusHours(8), null);

        assertTrue(eligibilityService.isEligible(student("EEE", "2021", "South Hall"), election));
    }

    @Test
    void shouldNotBeEligible_whenDepartmentDoesNotMatch() {
        Election election = new Election("CSE Society", null, START, START.plusHours(8), null);
        election.setEligibleDepartment(" cse ");

        assertTrue(eligibilityService.isEligible(student("CSE", "2022", "North Hall"), election));
        assertFalse(eligibilityService.isEligible(student("EEE", "2022", "North Hall"), election));
    }

    private static User student(String department, String batch, String hall) {
        User user = new User();
        user.setDepartment(department);
        user.setBatch(batch);
        user.setHall(hall);
        return user;
    }
}
