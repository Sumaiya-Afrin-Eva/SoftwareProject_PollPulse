package com.pollpulse.voting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionRepository;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs inside a rolled-back transaction so no voter rows are left behind for the
 * other integration tests.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class VoterRegistryIntegrationTest {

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
    private User voter;
    private Election election;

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

        LocalDateTime start = LocalDateTime.of(2099, 5, 1, 9, 0);
        election = electionRepository.save(
                new Election("Voter Import 2099", null, start, start.plusHours(8), admin));
    }

    @Test
    void shouldImportCsvAndReportUnknownEmails_whenAdminUploads_andRejectVoter() throws Exception {
        String unknownEmail = "ghost-" + UUID.randomUUID() + "@pollpulse.test";
        MockMultipartFile file = csvFile("email\n" + voter.getEmail() + "\n" + unknownEmail + "\n");

        mockMvc.perform(multipart("/api/elections/{id}/voters/import", election.getId())
                        .file(file)
                        .with(user(admin.getEmail()).roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(1))
                .andExpect(jsonPath("$.duplicates").value(0))
                .andExpect(jsonPath("$.notFound.length()").value(1))
                .andExpect(jsonPath("$.notFound[0]").value(unknownEmail))
                .andExpect(jsonPath("$.ineligible.length()").value(0));

        assertEquals(1L, voterRegistryRepository.countByElectionId(election.getId()));

        mockMvc.perform(multipart("/api/elections/{id}/voters/import", election.getId())
                        .file(csvFile("email\n" + voter.getEmail() + "\n"))
                        .with(user(voter.getEmail()).roles("VOTER"))
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    private static MockMultipartFile csvFile(String content) {
        return new MockMultipartFile(
                "file", "voters.csv", "text/csv", content.getBytes(StandardCharsets.UTF_8));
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
