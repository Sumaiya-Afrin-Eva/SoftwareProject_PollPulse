package com.pollpulse.auth;

import java.util.Locale;
import java.util.Set;

import com.pollpulse.exception.ConflictException;
import com.pollpulse.exception.ResourceNotFoundException;
import com.pollpulse.user.Role;
import com.pollpulse.user.RoleName;
import com.pollpulse.user.RoleRepository;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import com.pollpulse.user.UserResponse;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final Counter registrations;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            MeterRegistry meterRegistry) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.registrations = Counter.builder("pollpulse.registrations").register(meterRegistry);
    }

    public UserResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already registered");
        }

        Role voterRole = roleRepository.findByName(RoleName.ROLE_VOTER)
                .orElseThrow(() -> new IllegalStateException("Required role ROLE_VOTER is missing"));

        User user = new User();
        user.setName(request.name());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDepartment(request.department());
        user.setBatch(request.batch());
        user.setHall(request.hall());
        user.setRoles(Set.of(voterRole));

        User savedUser = userRepository.save(user);
        UserResponse response = UserResponse.from(savedUser);
        registrations.increment();
        return response;
    }

    public UserResponse getUserResponseByEmail(String email) {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return UserResponse.from(user);
    }
}
