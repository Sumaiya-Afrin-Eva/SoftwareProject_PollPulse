package com.pollpulse.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserPageController {

    @GetMapping("/admin/users")
    public String users() {
        return "admin-users";
    }
}
