package com.pollpulse.voting;

import com.pollpulse.exception.BadRequestException;
import com.pollpulse.exception.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/elections/{electionId}/voters")
public class VoterRegistryController {

    private static final int MAX_PAGE_SIZE = 100;

    private final VoterRegistryService voterRegistryService;

    public VoterRegistryController(VoterRegistryService voterRegistryService) {
        this.voterRegistryService = voterRegistryService;
    }

    @PostMapping(path = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ImportReport importVoters(
            Authentication authentication,
            @PathVariable Long electionId,
            @RequestParam("file") MultipartFile file) {
        return voterRegistryService.importVoters(electionId, file, authentication.getName());
    }

    @PostMapping("/auto-register")
    @PreAuthorize("hasRole('ADMIN')")
    public ImportReport autoRegister(Authentication authentication, @PathVariable Long electionId) {
        return voterRegistryService.autoRegister(electionId, authentication.getName());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
    public PageResponse<VoterResponse> list(
            @PathVariable Long electionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        if (page < 0) {
            throw new BadRequestException("Page must not be negative");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        return voterRegistryService.list(
                electionId, PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id")));
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public MyRegistrationResponse myRegistration(
            Authentication authentication, @PathVariable Long electionId) {
        return voterRegistryService.myRegistration(electionId, authentication.getName());
    }
}
