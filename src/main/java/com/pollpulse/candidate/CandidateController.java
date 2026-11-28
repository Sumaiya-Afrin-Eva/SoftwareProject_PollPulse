package com.pollpulse.candidate;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Every endpoint only requires a login; ownership, eligibility and phase rules are
 * enforced by {@link CandidateService}.
 */
@RestController
@RequestMapping("/api")
public class CandidateController {

    private final CandidateService candidateService;

    public CandidateController(CandidateService candidateService) {
        this.candidateService = candidateService;
    }

    @PostMapping("/candidates")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<CandidateResponse> apply(
            Authentication authentication,
            @Valid @RequestBody CandidateRequest request) {
        CandidateResponse created = candidateService.apply(authentication.getName(), request);
        return ResponseEntity.created(URI.create("/api/candidates/" + created.id())).body(created);
    }

    @PutMapping("/candidates/{id}")
    @PreAuthorize("isAuthenticated()")
    public CandidateResponse update(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody CandidateUpdateRequest request) {
        return candidateService.update(authentication.getName(), id, request);
    }

    @DeleteMapping("/candidates/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> withdraw(Authentication authentication, @PathVariable Long id) {
        candidateService.withdraw(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/positions/{positionId}/candidates")
    @PreAuthorize("isAuthenticated()")
    public List<CandidateResponse> listForPosition(Authentication authentication, @PathVariable Long positionId) {
        return candidateService.listForPosition(positionId, authentication.getName(), canManage(authentication));
    }

    @GetMapping("/candidates/me")
    @PreAuthorize("isAuthenticated()")
    public List<CandidateResponse> listMine(Authentication authentication) {
        return candidateService.listMine(authentication.getName());
    }

    private static boolean canManage(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(authority -> authority.equals("ROLE_ADMIN") || authority.equals("ROLE_COMMISSIONER"));
    }
}
