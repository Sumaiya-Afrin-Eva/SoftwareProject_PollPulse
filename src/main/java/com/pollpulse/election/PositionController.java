package com.pollpulse.election;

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

@RestController
@RequestMapping("/api")
public class PositionController {

    private final PositionService positionService;

    public PositionController(PositionService positionService) {
        this.positionService = positionService;
    }

    @PostMapping("/elections/{electionId}/positions")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
    public ResponseEntity<PositionResponse> create(
            Authentication authentication,
            @PathVariable Long electionId,
            @Valid @RequestBody PositionRequest request) {
        PositionResponse created = positionService.create(electionId, request, authentication.getName());
        return ResponseEntity.created(URI.create("/api/positions/" + created.id())).body(created);
    }

    @GetMapping("/elections/{electionId}/positions")
    @PreAuthorize("isAuthenticated()")
    public List<PositionResponse> list(Authentication authentication, @PathVariable Long electionId) {
        return positionService.list(electionId, canManage(authentication));
    }

    @PutMapping("/positions/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
    public PositionResponse update(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody PositionRequest request) {
        return positionService.update(id, request, authentication.getName());
    }

    @DeleteMapping("/positions/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
    public ResponseEntity<Void> delete(Authentication authentication, @PathVariable Long id) {
        positionService.delete(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    private static boolean canManage(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(authority -> authority.equals("ROLE_ADMIN") || authority.equals("ROLE_COMMISSIONER"));
    }
}
