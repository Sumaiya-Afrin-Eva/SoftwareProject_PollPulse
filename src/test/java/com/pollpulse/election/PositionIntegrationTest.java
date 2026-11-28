package com.pollpulse.election;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs inside a rolled-back transaction so no rows are left behind (other
 * integration tests delete all users in their setup).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PositionIntegrationTest {

    private static final LocalDateTime START = LocalDateTime.of(2099, 3, 1, 9, 0);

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
    private Election election;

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
        election = electionRepository.save(
                new Election("Student Council 2099", null, START, START.plusHours(8), commissioner));
    }

    @Test
    void shouldAddEditAndRemovePosition_whenCommissionerManagesDraftElection() throws Exception {
        String created = mockMvc.perform(post("/api/elections/{id}/positions", election.getId())
                        .with(asCommissioner())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"President\", \"maxWinners\": 1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.electionId").value(election.getId()))
                .andExpect(jsonPath("$.candidateCount").value(0))
                .andReturn().getResponse().getContentAsString();
        Long positionId = ((Number) JsonPath.read(created, "$.id")).longValue();

        mockMvc.perform(put("/api/positions/{id}", positionId)
                        .with(asCommissioner())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Vice President\", \"maxWinners\": 2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Vice President"))
                .andExpect(jsonPath("$.maxWinners").value(2));

        mockMvc.perform(get("/api/elections/{id}/positions", election.getId()).with(asCommissioner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(post("/api/elections/{id}/positions", election.getId())
                        .with(user(voter.getEmail()).roles("VOTER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Secretary\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/positions/{id}", positionId).with(asCommissioner()).with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/elections/{id}/positions", election.getId()).with(asCommissioner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    private RequestPostProcessor asCommissioner() {
        return user(commissioner.getEmail()).roles("COMMISSIONER");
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
