package com.pollpulse.web;

import java.util.Set;
import java.util.stream.Collectors;

import com.pollpulse.exception.ResourceNotFoundException;
import com.pollpulse.user.RoleName;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    private final UserRepository userRepository;

    public DashboardController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public String dashboard(@AuthenticationPrincipal UserDetails principal, Model model) {
        User user = userRepository.findByEmailIgnoreCase(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        Set<RoleName> roles = user.getRoles().stream()
                .map(role -> role.getName())
                .collect(Collectors.toSet());

        model.addAttribute("name", user.getName());
        model.addAttribute("roles", roles.stream().map(Enum::name)
                .map(name -> name.replace("ROLE_", "")).sorted().toList());

        // A user may hold more than one role. Candidate + voter gets a combined
        // workspace containing both sets of actions, not an either/or dashboard.
        if (roles.contains(RoleName.ROLE_ADMIN)) {
            return "dashboards/admin-dashboard";
        }
        if (roles.contains(RoleName.ROLE_COMMISSIONER)) {
            return "dashboards/commissioner-dashboard";
        }
        if (roles.contains(RoleName.ROLE_CANDIDATE) && roles.contains(RoleName.ROLE_VOTER)) {
            return "dashboards/candidate-voter-dashboard";
        }
        if (roles.contains(RoleName.ROLE_CANDIDATE)) {
            return "dashboards/candidate-dashboard";
        }
        if (roles.contains(RoleName.ROLE_VOTER)) {
            return "dashboards/voter-dashboard";
        }

        throw new org.springframework.security.access.AccessDeniedException(
                "Your account does not have a dashboard role assigned.");
    }
}
