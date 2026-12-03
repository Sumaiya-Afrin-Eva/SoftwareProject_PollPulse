package com.pollpulse.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The voter pages. They only pick the view; vote.js and results.js load and send
 * everything through the REST API in the browser.
 */
@Controller
@PreAuthorize("isAuthenticated()")
public class VotingPageController {

    @GetMapping("/elections/{id}/vote")
    public String vote(@PathVariable Long id, Model model) {
        model.addAttribute("electionId", id);
        return "vote";
    }

    @GetMapping("/elections/{id}/results")
    public String results(@PathVariable Long id, Model model) {
        model.addAttribute("electionId", id);
        return "results";
    }
}
