package com.pollpulse.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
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
class ElectionPagesIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldRedirectAnonymousToLogin_andRenderElectionsForLoggedInUser() throws Exception {
        mockMvc.perform(get("/elections"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        mockMvc.perform(get("/elections").with(user("voter@pollpulse.test").roles("VOTER")))
                .andExpect(status().isOk())
                .andExpect(view().name("elections"))
                .andExpect(content().string(containsString("id=\"election-list\"")))
                .andExpect(content().string(containsString("name=\"_csrf_header\"")))
                .andExpect(content().string(containsString("data-unread-badge")));
    }

    @Test
    void shouldRenderMyCandidacies_whenLoggedIn() throws Exception {
        mockMvc.perform(get("/my-candidacies").with(user("voter@pollpulse.test").roles("VOTER")))
                .andExpect(status().isOk())
                .andExpect(view().name("my-candidacies"))
                .andExpect(content().string(containsString("id=\"candidacy-list\"")));
    }
}
