package com.pollpulse.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Election and candidacy pages. They only pick the view; the pages load their data
 * from the REST API in the browser.
 */
@Controller
@PreAuthorize("isAuthenticated()")
public class ElectionPageController {

    @GetMapping("/elections")
    public String elections() {
        return "elections";
    }

    @GetMapping("/elections/{id}")
    public String electionDetail(@PathVariable Long id, Model model) {
        model.addAttribute("electionId", id);
        return "election-detail";
    }

    @GetMapping("/elections/{id}/apply")
    public String apply(@PathVariable Long id, Model model) {
        model.addAttribute("electionId", id);
        return "candidate-apply";
    }

    @GetMapping("/my-candidacies")
    public String myCandidacies() {
        return "my-candidacies";
    }
}
