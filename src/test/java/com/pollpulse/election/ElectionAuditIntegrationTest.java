package com.pollpulse.election;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs inside a rolled-back transaction so no election or audit rows are left behind
 * (other integration tests delete all users in their setup).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ElectionAuditIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    private User commissioner;

    @BeforeEach
    void setUp() {
        for (RoleName roleName : RoleName.values()) {
            roleRepository.findByName(roleName).orElseGet(() -> roleRepository.save(new Role(roleName)));
        }
        User user = new User();
        user.setName("Election Commissioner");
        user.setEmail("commissioner-" + UUID.randomUUID() + "@pollpulse.test");
        user.setPasswordHash("not-a-real-hash");
        user.setRoles(Set.of(roleRepository.findByName(RoleName.ROLE_COMMISSIONER).orElseThrow()));
        commissioner = userRepository.save(user);
    }

    @Test
    void shouldShowElectionCreatedEntry_whenAdminReadsAuditLog() throws Exception {
        String created = mockMvc.perform(post("/api/elections")
                        .with(user(commissioner.getEmail()).roles("COMMISSIONER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Student Council 2099",
                                  "startTime": "2099-03-01T09:00:00",
                                  "endTime": "2099-03-01T17:00:00"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long electionId = ((Number) JsonPath.read(created, "$.id")).longValue();

        mockMvc.perform(get("/api/audit")
                        .param("action", "ELECTION_CREATED")
                        .with(user("admin@pollpulse.test").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.entityId == " + electionId + ")].action",
                        contains("ELECTION_CREATED")))
                .andExpect(jsonPath("$.content[?(@.entityId == " + electionId + ")].entityType",
                        contains("Election")))
                .andExpect(jsonPath("$.content[?(@.entityId == " + electionId + ")].actorName",
                        contains("Election Commissioner")));
    }
}
