package com.pollpulse.tally;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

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
import com.pollpulse.voting.Vote;
import com.pollpulse.voting.VoteHashService;
import com.pollpulse.voting.VoteRepository;
import com.pollpulse.voting.VoterRegistry;
import com.pollpulse.voting.VoterRegistryRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Results, visibility and the publish guard against the real H2 database. Each test
 * rolls back, so votes and status changes do not leak into other tests.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ResultsIntegrationTest {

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
    private CandidateRepository candidateRepository;

    @Autowired
    private VoterRegistryRepository voterRegistryRepository;

    @Autowired
    private VoteRepository voteRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    private User admin;
    private User commissioner;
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
                "Election Admin", "admin-" + unique + "@pollpulse.test", "CSE", RoleName.ROLE_ADMIN));
        commissioner = userRepository.save(newUser(
                "Commissioner", "commissioner-" + unique + "@pollpulse.test", "EEE", RoleName.ROLE_COMMISSIONER));
        voter = userRepository.save(newUser(
                "Campus Voter", "voter-" + unique + "@pollpulse.test", "CSE", RoleName.ROLE_VOTER));
        User candidateUser = userRepository.save(newUser(
                "Candidate One", "candidate-" + unique + "@pollpulse.test", "CSE", RoleName.ROLE_CANDIDATE));

        LocalDateTime start = LocalDateTime.of(2099, 5, 1, 9, 0);
        election = new Election("Results 2099", null, start, start.plusHours(8), admin);
        election.setStatus(ElectionStatus.OPEN);
        election = electionRepository.save(election);

        position = positionRepository.save(new Position(election, "President", 1));
        candidate = new Candidate(candidateUser, position, "A manifesto");
        candidate.setStatus(CandidateStatus.APPROVED);
        candidate = candidateRepository.save(candidate);

        voterRegistryRepository.save(new VoterRegistry(election, voter));
    }

    @Test
    void shouldReturnForbidden_whenResultsAreRequestedWhileElectionIsOpen() throws Exception {
        mockMvc.perform(get("/api/elections/{id}/results", election.getId())
                        .with(user(voter.getEmail()).roles("VOTER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Results are not available yet"));
    }

    @Test
    void shouldShowResultsToCommissioner_whenElectionIsClosed() throws Exception {
        storeVote();
        closeElection();

        mockMvc.perform(get("/api/elections/{id}/results", election.getId())
                        .with(user(commissioner.getEmail()).roles("COMMISSIONER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.positions[0].totalVotes").value(1))
                .andExpect(jsonPath("$.positions[0].winnerIds[0]").value(candidate.getId()))
                .andExpect(jsonPath("$.positions[0].candidates[0].candidateId").value(candidate.getId()))
                .andExpect(jsonPath("$.positions[0].candidates[0].votes").value(1));
    }

    @Test
    void shouldShowResultsToVoter_whenElectionIsPublished() throws Exception {
        storeVote();
        election.setStatus(ElectionStatus.PUBLISHED);
        electionRepository.saveAndFlush(election);

        mockMvc.perform(get("/api/elections/{id}/results", election.getId())
                        .with(user(voter.getEmail()).roles("VOTER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.positions[0].winnerIds[0]").value(candidate.getId()));
    }

    @Test
    void shouldRejectPublishing_whenAVoteHashWasChanged() throws Exception {
        Vote vote = storeVote();
        closeElection();
        entityManager.flush();
        entityManager.clear();

        jdbcTemplate.update(
                "update votes set vote_hash = ? where id = ?",
                "tampered-hash",
                vote.getId());

        mockMvc.perform(patch("/api/elections/{id}/status", election.getId())
                        .with(user(admin.getEmail()).roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PUBLISHED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Vote chain verification failed, results cannot be published"));
    }

    private Vote storeVote() {
        String previousHash = voteRepository.findTopByElectionIdOrderByIdDesc(election.getId())
                .map(Vote::getVoteHash)
                .orElse("GENESIS-" + election.getId());
        LocalDateTime castAt = LocalDateTime.of(2099, 5, 1, 10, 0).truncatedTo(ChronoUnit.MILLIS);
        String voteHash = VoteHashService.compute(
                previousHash, election.getId(), position.getId(), candidate.getId(), castAt);
        Vote vote = voteRepository.save(
                new Vote(election, position, candidate, voteHash, previousHash, castAt));

        VoterRegistry registry = voterRegistryRepository
                .findByElectionIdAndUserId(election.getId(), voter.getId())
                .orElseThrow();
        registry.setHasVoted(true);
        voterRegistryRepository.save(registry);
        return vote;
    }

    private void closeElection() {
        election.setStatus(ElectionStatus.CLOSED);
        electionRepository.saveAndFlush(election);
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
