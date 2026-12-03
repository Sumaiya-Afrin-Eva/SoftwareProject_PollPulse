package com.pollpulse.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Election management pages for commissioners and admins. They only pick the view;
 * admin-elections.js and admin-election.js load and change data through the REST API.
 */
@Controller
@PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
public class AdminElectionPageController {

    @GetMapping("/admin/elections")
    public String elections() {
        return "admin-elections";
    }

    @GetMapping("/admin/elections/{id}")
    public String manage(@PathVariable Long id, Model model) {
        model.addAttribute("electionId", id);
        return "admin-election";
    }
}
