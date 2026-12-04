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
class VotingPagesIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldRedirectAnonymousVoterToLogin() throws Exception {
        mockMvc.perform(get("/elections/1/vote"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void shouldRenderResultsViewForLoggedInVoter() throws Exception {
        mockMvc.perform(get("/elections/1/results")
                        .with(user("voter@pollpulse.test").roles("VOTER")))
                .andExpect(status().isOk())
                .andExpect(view().name("results"))
                .andExpect(content().string(containsString("id=\"results-body\"")))
                .andExpect(content().string(containsString("name=\"_csrf_header\"")));
    }
}
