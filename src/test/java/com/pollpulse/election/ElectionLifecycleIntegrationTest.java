package com.pollpulse.election;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import com.pollpulse.notification.NotificationRepository;
import com.pollpulse.user.Role;
import com.pollpulse.user.RoleName;
import com.pollpulse.user.RoleRepository;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs inside a rolled-back transaction so no election or notification rows are left
 * behind (other integration tests delete all users in their setup).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ElectionLifecycleIntegrationTest {

    private static final LocalDateTime START = LocalDateTime.of(2099, 3, 1, 9, 0);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private ElectionRepository electionRepository;

    @Autowired
    private PositionRepository positionRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    private User commissioner;
    private User cseVoter;
    private User eeeVoter;

    @BeforeEach
    void setUp() {
        for (RoleName roleName : RoleName.values()) {
            roleRepository.findByName(roleName).orElseGet(() -> roleRepository.save(new Role(roleName)));
        }
        String unique = UUID.randomUUID().toString();
        commissioner = userRepository.save(newUser(
                "Election Commissioner", "commissioner-" + unique + "@pollpulse.test", "CSE",
                RoleName.ROLE_COMMISSIONER));
        cseVoter = userRepository.save(newUser(
                "CSE Voter", "cse-voter-" + unique + "@pollpulse.test", "CSE", RoleName.ROLE_VOTER));
        eeeVoter = userRepository.save(newUser(
                "EEE Voter", "eee-voter-" + unique + "@pollpulse.test", "EEE", RoleName.ROLE_VOTER));
    }

    @Test
    void shouldMoveFromDraftToPublished_whenCommissionerChangesStatus() throws Exception {
        Election election = new Election("Student Council 2099", null, START, START.plusHours(8), commissioner);
        election.setEligibleDepartment("CSE");
        electionRepository.save(election);
        positionRepository.save(new Position(election, "President", 1));

        changeStatus(election.getId(), "SCHEDULED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.allowedNextStatuses", contains("DRAFT", "OPEN")));
        changeStatus(election.getId(), "OPEN")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));
        changeStatus(election.getId(), "CLOSED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));
        changeStatus(election.getId(), "PUBLISHED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.allowedNextStatuses").isEmpty());

        // Opened, closed and results published: three notices for the eligible voter only.
        assertEquals(3, notificationRepository.countByUserIdAndReadFalse(cseVoter.getId()));
        assertEquals(0, notificationRepository.countByUserIdAndReadFalse(eeeVoter.getId()));
    }

    @Test
    void shouldReturnConflict_whenTransitionIsInvalid() throws Exception {
        Election election = electionRepository.save(
                new Election("Club Election 2099", null, START, START.plusHours(8), commissioner));

        changeStatus(election.getId(), "OPEN")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Cannot move an election from DRAFT to OPEN"));

        assertEquals(ElectionStatus.DRAFT, electionRepository.findById(election.getId()).orElseThrow().getStatus());
    }

    private ResultActions changeStatus(Long electionId, String status) throws Exception {
        return mockMvc.perform(patch("/api/elections/{id}/status", electionId)
                .with(user(commissioner.getEmail()).roles("COMMISSIONER"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"" + status + "\"}"));
    }

    private User newUser(String name, String email, String department, RoleName roleName) {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPasswordHash("not-a-real-hash");
        user.setDepartment(department);
        user.setBatch("2022");
        user.setHall("North Hall");
        user.setRoles(Set.of(roleRepository.findByName(roleName).orElseThrow()));
        return user;
    }
}
