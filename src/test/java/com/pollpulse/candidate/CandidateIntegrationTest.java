package com.pollpulse.candidate;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.election.ElectionStatus;
import com.pollpulse.election.Position;
import com.pollpulse.election.PositionRepository;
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
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs inside a rolled-back transaction so no rows are left behind (other
 * integration tests delete all users in their setup).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CandidateIntegrationTest {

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

    private User applicant;
    private User otherVoter;
    private Position position;

    @BeforeEach
    void setUp() {
        for (RoleName roleName : RoleName.values()) {
            roleRepository.findByName(roleName).orElseGet(() -> roleRepository.save(new Role(roleName)));
        }
        String unique = UUID.randomUUID().toString();
        User commissioner = userRepository.save(newUser(
                "Election Commissioner", "commissioner-" + unique + "@pollpulse.test", RoleName.ROLE_COMMISSIONER));
        applicant = userRepository.save(newUser(
                "Applicant Voter", "applicant-" + unique + "@pollpulse.test", RoleName.ROLE_VOTER));
        otherVoter = userRepository.save(newUser(
                "Other Voter", "other-" + unique + "@pollpulse.test", RoleName.ROLE_VOTER));

        Election election = new Election("Student Council 2099", null, START, START.plusHours(8), commissioner);
        election.setEligibleDepartment("CSE");
        election.setStatus(ElectionStatus.SCHEDULED);
        electionRepository.save(election);
        position = positionRepository.save(new Position(election, "President", 1));
    }

    @Test
    void shouldShowPendingCandidacyOnlyToApplicant_whenVoterAppliesForScheduledElection() throws Exception {
        mockMvc.perform(post("/api/candidates")
                        .with(user(applicant.getEmail()).roles("VOTER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"positionId": %d, "manifesto": "Longer library hours"}
                                """.formatted(position.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.userName").value("Applicant Voter"))
                .andExpect(jsonPath("$.positionTitle").value("President"));

        mockMvc.perform(get("/api/candidates/me").with(user(applicant.getEmail()).roles("VOTER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("PENDING"));

        mockMvc.perform(get("/api/positions/{id}/candidates", position.getId())
                        .with(user(applicant.getEmail()).roles("VOTER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/positions/{id}/candidates", position.getId())
                        .with(user(otherVoter.getEmail()).roles("VOTER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        User reloaded = userRepository.findById(applicant.getId()).orElseThrow();
        assertTrue(reloaded.getRoles().stream().anyMatch(role -> role.getName() == RoleName.ROLE_CANDIDATE));
    }

    private User newUser(String name, String email, RoleName roleName) {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPasswordHash("not-a-real-hash");
        user.setDepartment("CSE");
        user.setBatch("2022");
        user.setHall("North Hall");
        user.setRoles(Set.of(roleRepository.findByName(roleName).orElseThrow()));
        return user;
    }
}
