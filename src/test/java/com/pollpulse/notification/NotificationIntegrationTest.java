package com.pollpulse.notification;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import java.util.UUID;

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
 * Runs inside a rolled-back transaction so no notification rows are left behind
 * (other integration tests delete all users in their setup).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NotificationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationRepository notificationRepository;

    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        for (RoleName roleName : RoleName.values()) {
            roleRepository.findByName(roleName).orElseGet(() -> roleRepository.save(new Role(roleName)));
        }
        Role voter = roleRepository.findByName(RoleName.ROLE_VOTER).orElseThrow();
        String unique = UUID.randomUUID().toString();
        alice = userRepository.save(newUser("Alice Voter", "alice-" + unique + "@pollpulse.test", voter));
        bob = userRepository.save(newUser("Bob Voter", "bob-" + unique + "@pollpulse.test", voter));
    }

    @Test
    void shouldListOwnNotificationsAndUnreadCount_whenAuthenticated() throws Exception {
        notificationService.notifyUser(alice, NotificationType.ELECTION_OPENED, "Student Council voting is open");
        notificationService.notifyUser(alice, NotificationType.GENERAL, "Welcome to PollPulse");
        notificationService.notifyUser(bob, NotificationType.GENERAL, "A message only for Bob");

        mockMvc.perform(get("/api/notifications").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].message",
                        containsInAnyOrder("Student Council voting is open", "Welcome to PollPulse")));

        mockMvc.perform(get("/api/notifications/unread-count").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2));

        Long firstId = notificationRepository.findByUserIdAndReadFalse(alice.getId()).get(0).getId();
        mockMvc.perform(patch("/api/notifications/{id}/read", firstId)
                        .with(user(alice.getEmail()))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notifications")
                        .param("unreadOnly", "true")
                        .with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(patch("/api/notifications/read-all")
                        .with(user(alice.getEmail()))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notifications/unread-count").with(user(alice.getEmail())))
                .andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void shouldReturnNotFound_whenMarkingAnotherUsersNotification() throws Exception {
        notificationService.notifyUser(alice, NotificationType.GENERAL, "Only for Alice");
        Long aliceNotificationId = notificationRepository.findByUserIdAndReadFalse(alice.getId()).get(0).getId();

        mockMvc.perform(patch("/api/notifications/{id}/read", aliceNotificationId)
                        .with(user(bob.getEmail()))
                        .with(csrf()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/notifications/unread-count").with(user(alice.getEmail())))
                .andExpect(jsonPath("$.count").value(1));
    }

    private static User newUser(String name, String email, Role role) {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPasswordHash("not-a-real-hash");
        user.setDepartment("CSE");
        user.setBatch("2022");
        user.setHall("North Hall");
        user.setRoles(Set.of(role));
        return user;
    }
}
