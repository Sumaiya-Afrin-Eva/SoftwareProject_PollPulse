package com.pollpulse.election;

import java.net.URI;
import java.time.LocalDateTime;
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

@RestController
@RequestMapping("/api/elections")
public class ElectionController {

    private final ElectionService electionService;
    private final ElectionLifecycleService electionLifecycleService;

    public ElectionController(ElectionService electionService, ElectionLifecycleService electionLifecycleService) {
        this.electionService = electionService;
        this.electionLifecycleService = electionLifecycleService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
    public ResponseEntity<ElectionResponse> create(
            Authentication authentication,
            @Valid @RequestBody ElectionRequest request) {
        ElectionResponse created = electionService.create(authentication.getName(), request, LocalDateTime.now());
        return ResponseEntity.created(URI.create("/api/elections/" + created.id())).body(created);
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<ElectionResponse> list(
            Authentication authentication,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        if (page < 0) {
            throw new BadRequestException("Page must not be negative");
        }
        if (size < 1 || size > 100) {
            throw new BadRequestException("Page size must be between 1 and 100");
        }
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "startTime", "id"));
        return electionService.list(parseStatus(status), pageable, canManage(authentication));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ElectionResponse get(Authentication authentication, @PathVariable Long id) {
        return electionService.get(id, canManage(authentication));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
    public ElectionResponse update(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody ElectionRequest request) {
        return electionService.update(id, request, authentication.getName(), LocalDateTime.now());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
    public ResponseEntity<Void> delete(Authentication authentication, @PathVariable Long id) {
        electionService.delete(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
    public ElectionResponse changeStatus(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody StatusChangeRequest request) {
        electionLifecycleService.changeStatus(id, request.status(), authentication.getName());
        return electionService.get(id, true);
    }

    private static ElectionStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return ElectionStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("Unknown election status: " + status);
        }
    }

    private static boolean canManage(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(authority -> authority.equals("ROLE_ADMIN") || authority.equals("ROLE_COMMISSIONER"));
    }
}
