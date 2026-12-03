package com.pollpulse.voting;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.pollpulse.candidate.Candidate;
import com.pollpulse.candidate.CandidateRepository;
import com.pollpulse.candidate.CandidateStatus;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * End-to-end flow against the real H2 database: token, ballot, receipt and chain
 * verification. Every test rolls back, so no vote rows leak into other tests.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class VotingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private ElectionRepository electionRepository;

    @Autowired
    private PositionRepository positionRepository;

    @Autowired
    private CandidateRepository candidateRepository;

    @Autowired
    private VoterRegistryRepository voterRegistryRepository;

    private User admin;
    private User voter;
    private Election election;
    private Position position;
    private Candidate candidate;

    @BeforeEach
    void setUp() {
        for (RoleName roleName : RoleName.values()) {
            roleRepository.findByName(roleName).orElseGet(() -> roleRepository.save(new Role(roleName)));
        }

        String unique = UUID.randomUUID().toString();
        admin = userRepository.save(newUser(
                "Election Admin", "admin-" + unique + "@pollpulse.test", RoleName.ROLE_ADMIN));
        voter = userRepository.save(newUser(
                "Campus Voter", "voter-" + unique + "@pollpulse.test", RoleName.ROLE_VOTER));
        User candidateUser = userRepository.save(newUser(
                "Candidate One", "candidate-" + unique + "@pollpulse.test", RoleName.ROLE_CANDIDATE));

        LocalDateTime start = LocalDateTime.of(2099, 5, 1, 9, 0);
        election = new Election("Voting 2099", null, start, start.plusHours(8), admin);
        election.setStatus(ElectionStatus.OPEN);
        election = electionRepository.save(election);

        position = positionRepository.save(new Position(election, "President", 1));
        candidate = new Candidate(candidateUser, position, "A manifesto");
        candidate.setStatus(CandidateStatus.APPROVED);
        candidate = candidateRepository.save(candidate);

        voterRegistryRepository.save(new VoterRegistry(election, voter));
    }

    @Test
    void shouldCastBallotAndReturnReceipt_whenVoterIsRegistered() throws Exception {
        mockMvc.perform(get("/api/elections/{id}/ballot", election.getId())
                        .with(user(voter.getEmail()).roles("VOTER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.positions[0].id").value(position.getId()))
                .andExpect(jsonPath("$.positions[0].candidates[0].id").value(candidate.getId()));

        String token = obtainToken();

        cast(token)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptCode").isNotEmpty())
                .andExpect(jsonPath("$.castAt").exists());

        VoterRegistry updated = voterRegistryRepository
                .findByElectionIdAndUserId(election.getId(), voter.getId())
                .orElseThrow();
        assertTrue(updated.isHasVoted());
        assertNull(updated.getTokenHash());
        assertNull(updated.getTokenExpiry());
        assertNotNull(updated.getReceiptCode());
        assertEquals(10, updated.getReceiptCode().length());
    }

    @Test
    void shouldRejectSecondBallot_whenVoterAlreadyVoted() throws Exception {
        String token = obtainToken();

        cast(token).andExpect(status().isCreated());
        cast(token).andExpect(status().isConflict());
    }

    @Test
    void shouldReportValidChain_whenAdminVerifiesTheVotes() throws Exception {
        String token = obtainToken();
        cast(token).andExpect(status().isCreated());

        mockMvc.perform(get("/api/elections/{id}/votes/verify", election.getId())
                        .with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.checkedCount").value(1))
                .andExpect(jsonPath("$.firstBrokenVoteId").value(nullValue()));
    }

    private String obtainToken() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/elections/{id}/ballot-token", election.getId())
                        .with(user(voter.getEmail()).roles("VOTER"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private ResultActions cast(String token) throws Exception {
        BallotRequest request = new BallotRequest(
                token, List.of(new VoteChoice(position.getId(), candidate.getId())));
        return mockMvc.perform(post("/api/elections/{id}/vote", election.getId())
                .with(user(voter.getEmail()).roles("VOTER"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));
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
