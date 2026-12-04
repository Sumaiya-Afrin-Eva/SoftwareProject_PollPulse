package com.pollpulse.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Admin pages for the voter registry, live turnout and the audit trail. They only
 * pick the view; admin-voters.js, admin-turnout.js and admin-audit.js load the data
 * through the REST API.
 */
@Controller
public class VotingAdminPageController {

    @GetMapping("/admin/elections/{id}/voters")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
    public String voters(@PathVariable Long id, Model model) {
        model.addAttribute("electionId", id);
        return "admin-voters";
    }

    @GetMapping("/admin/elections/{id}/turnout")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
    public String turnout(@PathVariable Long id, Model model) {
        model.addAttribute("electionId", id);
        return "admin-turnout";
    }

    @GetMapping("/admin/audit")
    @PreAuthorize("hasRole('ADMIN')")
    public String audit() {
        return "admin-audit";
    }
}
