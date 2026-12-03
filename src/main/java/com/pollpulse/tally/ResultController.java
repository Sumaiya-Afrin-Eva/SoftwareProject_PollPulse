package com.pollpulse.tally;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/elections/{electionId}")
public class ResultController {

    private final ResultService resultService;

    public ResultController(ResultService resultService) {
        this.resultService = resultService;
    }

    /** Any signed-in user may ask; the service decides whether this state shows them. */
    @GetMapping("/results")
    @PreAuthorize("isAuthenticated()")
    public ElectionResultResponse results(
            Authentication authentication,
            @PathVariable Long electionId) {
        return resultService.results(electionId, canManage(authentication));
    }

    /** Turnout is a management figure, so it never needs the result visibility rules. */
    @GetMapping("/turnout")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
    public TurnoutResponse turnout(@PathVariable Long electionId) {
        return resultService.turnout(electionId);
    }

    private static boolean canManage(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(authority -> authority.equals("ROLE_ADMIN") || authority.equals("ROLE_COMMISSIONER"));
    }
}
