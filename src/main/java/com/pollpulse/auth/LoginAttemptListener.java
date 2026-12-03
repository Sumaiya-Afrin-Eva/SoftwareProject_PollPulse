package com.pollpulse.auth;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

@Component
public class LoginAttemptListener {

    private final LoginAttemptService loginAttemptService;
    private final Counter loginFailures;

    public LoginAttemptListener(LoginAttemptService loginAttemptService, MeterRegistry meterRegistry) {
        this.loginAttemptService = loginAttemptService;
        this.loginFailures = Counter.builder("pollpulse.login.failures").register(meterRegistry);
    }

    @EventListener
    public void onBadCredentials(AuthenticationFailureBadCredentialsEvent event) {
        loginFailures.increment();
        loginAttemptService.recordFailure(event.getAuthentication().getName());
    }

    @EventListener
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        loginAttemptService.recordSuccess(event.getAuthentication().getName());
    }
}
