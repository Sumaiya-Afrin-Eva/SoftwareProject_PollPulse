package com.pollpulse.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;

@Configuration
public class ActuatorSecurityConfig {

    @Bean
    @Order(1)
    public SecurityFilterChain actuatorSecurityFilterChain(
            HttpSecurity http,
            PasswordEncoder passwordEncoder,
            @Value("${app.monitor.user:}") String monitorUser,
            @Value("${app.monitor.password:}") String monitorPassword) throws Exception {
        boolean monitorCredentialsConfigured =
                StringUtils.hasText(monitorUser) && StringUtils.hasText(monitorPassword);

        http
                .securityMatcher("/actuator/**")
                .authorizeHttpRequests(authorize -> {
                    authorize.requestMatchers("/actuator/health", "/actuator/info").permitAll();
                    if (monitorCredentialsConfigured) {
                        authorize.anyRequest().hasRole("MONITOR");
                    } else {
                        authorize.anyRequest().denyAll();
                    }
                })
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(Customizer.withDefaults());

        if (monitorCredentialsConfigured) {
            http.userDetailsService(new InMemoryUserDetailsManager(
                    User.withUsername(monitorUser)
                            .password(passwordEncoder.encode(monitorPassword))
                            .roles("MONITOR")
                            .build()));
        }

        return http.build();
    }
}
