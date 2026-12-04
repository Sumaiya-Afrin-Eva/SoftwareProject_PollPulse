package com.pollpulse.config;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ActuatorSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Value("${app.monitor.user}")
    private String monitorUser;

    @Value("${app.monitor.password}")
    private String monitorPassword;

    @Test
    void shouldAllowHealthWithoutCredentials_whenHealthEndpointIsPublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    @Test
    void shouldRejectPrometheusWithoutCredentials_whenEndpointIsSecured() throws Exception {
        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldAllowPrometheusWithMonitoringCredentials_whenEndpointIsSecured() throws Exception {
        mockMvc.perform(get("/actuator/prometheus")
                        .with(httpBasic(monitorUser, monitorPassword)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("pollpulse_login_failures_total")))
                .andExpect(content().string(containsString("pollpulse_registrations_total")));
    }
}
