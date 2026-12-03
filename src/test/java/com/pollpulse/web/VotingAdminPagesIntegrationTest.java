package com.pollpulse.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VotingAdminPagesIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldForbidVoter_andAllowAdmin_onAuditPage() throws Exception {
        mockMvc.perform(get("/admin/audit").with(user("voter@pollpulse.test").roles("VOTER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/audit").with(user("admin@pollpulse.test").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-audit"))
                .andExpect(content().string(containsString("id=\"audit-rows\"")))
                .andExpect(content().string(containsString("name=\"_csrf_header\"")));
    }

    @Test
    void shouldRenderTurnoutPage_whenCommissioner() throws Exception {
        mockMvc.perform(get("/admin/elections/{id}/turnout", 42)
                        .with(user("commissioner@pollpulse.test").roles("COMMISSIONER")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-turnout"))
                .andExpect(content().string(containsString("data-election-id=\"42\"")))
                .andExpect(content().string(containsString("id=\"turnout-percentage\"")))
                .andExpect(content().string(containsString("id=\"verify-chain\"")));
    }
}
