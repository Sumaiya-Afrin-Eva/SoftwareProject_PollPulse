package com.pollpulse.voting;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.election.ElectionStatus;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Covers the three outcomes of the endpoint in one test, as the guide asks:
 * an issued token, an unregistered voter, and an election that is not open.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BallotTokenIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private ElectionRepository electionRepository;

    @Autowired
    private VoterRegistryRepository voterRegistryRepository;

    private User admin;
    private User registeredVoter;
    private User unregisteredVoter;
    private Election openElection;

    @BeforeEach
    void setUp() {
        for (RoleName roleName : RoleName.values()) {
            roleRepository.findByName(roleName).orElseGet(() -> roleRepository.save(new Role(roleName)));
        }

        String unique = UUID.randomUUID().toString();
        admin = userRepository.save(newUser("Election Admin", "admin-" + unique + "@pollpulse.test", RoleName.ROLE_ADMIN));
        registeredVoter = userRepository.save(newUser(
                "Registered Voter", "registered-" + unique + "@pollpulse.test", RoleName.ROLE_VOTER));
        unregisteredVoter = userRepository.save(newUser(
                "Unregistered Voter", "unregistered-" + unique + "@pollpulse.test", RoleName.ROLE_VOTER));

        LocalDateTime start = LocalDateTime.of(2099, 5, 1, 9, 0);
        openElection = new Election("Open Election 2099", null, start, start.plusHours(8), admin);
        openElection.setStatus(ElectionStatus.OPEN);
        openElection = electionRepository.save(openElection);

        voterRegistryRepository.save(new VoterRegistry(openElection, registeredVoter));
    }

    @Test
    void shouldIssueTokenToRegisteredVoter_andRejectUnregisteredVoterAndClosedElection() throws Exception {
        mockMvc.perform(post("/api/elections/{id}/ballot-token", openElection.getId())
                        .with(user(registeredVoter.getEmail()).roles("VOTER"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").exists());

        assertNotNull(voterRegistryRepository
                .findByElectionIdAndUserId(openElection.getId(), registeredVoter.getId())
                .orElseThrow()
                .getTokenHash(), "only the hash of the issued token is stored");

        mockMvc.perform(post("/api/elections/{id}/ballot-token", openElection.getId())
                        .with(user(unregisteredVoter.getEmail()).roles("VOTER"))
                        .with(csrf()))
                .andExpect(status().isForbidden());

        Election draftElection = electionRepository.save(new Election(
                "Draft Election 2099", null,
                LocalDateTime.of(2099, 6, 1, 9, 0), LocalDateTime.of(2099, 6, 1, 17, 0), admin));

        mockMvc.perform(post("/api/elections/{id}/ballot-token", draftElection.getId())
                        .with(user(registeredVoter.getEmail()).roles("VOTER"))
                        .with(csrf()))
                .andExpect(status().isConflict());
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
