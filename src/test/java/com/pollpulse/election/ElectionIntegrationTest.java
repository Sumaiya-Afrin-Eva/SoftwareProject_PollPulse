package com.pollpulse.election;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs inside a rolled-back transaction so no election rows are left behind
 * (other integration tests delete all users in their setup).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ElectionIntegrationTest {

    private static final String ELECTION_JSON = """
            {
              "title": "Student Council 2099",
              "description": "Annual council election",
              "startTime": "2099-03-01T09:00:00",
              "endTime": "2099-03-01T17:00:00",
              "eligibleDepartment": "CSE"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private ElectionRepository electionRepository;

    private User commissioner;
    private User voter;

    @BeforeEach
    void setUp() {
        for (RoleName roleName : RoleName.values()) {
            roleRepository.findByName(roleName).orElseGet(() -> roleRepository.save(new Role(roleName)));
        }
        String unique = UUID.randomUUID().toString();
        commissioner = userRepository.save(newUser(
                "Election Commissioner", "commissioner-" + unique + "@pollpulse.test", RoleName.ROLE_COMMISSIONER));
        voter = userRepository.save(newUser(
                "Campus Voter", "voter-" + unique + "@pollpulse.test", RoleName.ROLE_VOTER));
    }

    @Test
    void shouldCreateAndReadElection_whenCommissioner() throws Exception {
        MockHttpServletResponse created = mockMvc.perform(post("/api/elections")
                        .with(user(commissioner.getEmail()).roles("COMMISSIONER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ELECTION_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.ballotType").value("SINGLE_CHOICE"))
                .andExpect(jsonPath("$.createdByName").value("Election Commissioner"))
                .andExpect(jsonPath("$.positionCount").value(0))
                .andReturn().getResponse();
        Long id = ((Number) JsonPath.read(created.getContentAsString(), "$.id")).longValue();
        assertEquals("/api/elections/" + id, created.getHeader("Location"));

        mockMvc.perform(get("/api/elections/{id}", id)
                        .with(user(commissioner.getEmail()).roles("COMMISSIONER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Student Council 2099"))
                .andExpect(jsonPath("$.eligibleDepartment").value("CSE"));

        mockMvc.perform(get("/api/elections")
                        .param("status", "draft")
                        .with(user(commissioner.getEmail()).roles("COMMISSIONER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == " + id + ")]").exists());
    }

    @Test
    void shouldReturnForbidden_whenVoterCreatesElection() throws Exception {
        mockMvc.perform(post("/api/elections")
                        .with(user(voter.getEmail()).roles("VOTER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ELECTION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReturnNotFound_whenVoterReadsDraftElection() throws Exception {
        LocalDateTime start = LocalDateTime.of(2099, 3, 1, 9, 0);
        Election draft = electionRepository.save(
                new Election("Hidden Draft", null, start, start.plusHours(8), commissioner));

        mockMvc.perform(get("/api/elections/{id}", draft.getId())
                        .with(user(voter.getEmail()).roles("VOTER")))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/elections")
                        .with(user(voter.getEmail()).roles("VOTER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == " + draft.getId() + ")]").doesNotExist());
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
