package com.pollpulse.candidate;

import java.net.URI;
import java.util.List;
import java.util.Locale;

import com.pollpulse.exception.BadRequestException;
import com.pollpulse.exception.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Nomination endpoints only require a login; ownership, eligibility and phase rules
 * are enforced by {@link CandidateService}. Reviewing is for commissioners.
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

    @PatchMapping("/candidates/{id}/review")
    @PreAuthorize("hasRole('COMMISSIONER')")
    public CandidateResponse review(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody ReviewRequest request) {
        return candidateService.review(authentication.getName(), id, request);
    }

    /** Review queue for one election; shows PENDING candidates unless another status is asked for. */
    @GetMapping("/elections/{electionId}/candidates")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
    public PageResponse<CandidateResponse> reviewQueue(
            @PathVariable Long electionId,
            @RequestParam(defaultValue = "PENDING") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (page < 0) {
            throw new BadRequestException("Page must not be negative");
        }
        if (size < 1 || size > 100) {
            throw new BadRequestException("Page size must be between 1 and 100");
        }
        PageRequest pageable = PageRequest.of(page, size, Sort.by("createdAt", "id"));
        return candidateService.reviewQueue(electionId, parseStatus(status), pageable);
    }

    private static CandidateStatus parseStatus(String status) {
        try {
            return CandidateStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("Unknown candidate status: " + status);
        }
    }

    private static boolean canManage(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(authority -> authority.equals("ROLE_ADMIN") || authority.equals("ROLE_COMMISSIONER"));
    }
}
