package com.pollpulse.voting;

import com.pollpulse.audit.AuditAction;
import com.pollpulse.audit.AuditService;
import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionPublishGuard;
import com.pollpulse.exception.ConflictException;
import org.springframework.stereotype.Component;

/**
 * Refuses to publish results when the stored votes no longer match their hash chain,
 * so a tampered ballot blocks the announcement instead of being counted.
 */
@Component
public class VoteChainPublishGuard implements ElectionPublishGuard {

    private static final String ENTITY_TYPE = "Election";

    private final VoteChainService voteChainService;
    private final AuditService auditService;

    public VoteChainPublishGuard(VoteChainService voteChainService, AuditService auditService) {
        this.voteChainService = voteChainService;
        this.auditService = auditService;
    }

    @Override
    public void verifyBeforePublish(Election election) {
        VoteChainVerification verification = voteChainService.verify(election.getId());

        auditService.log(
                null,
                AuditAction.VOTE_CHAIN_VERIFIED,
                ENTITY_TYPE,
                election.getId(),
                verification.valid()
                        ? "Vote chain verified (" + verification.checkedCount() + " votes)"
                        : "Vote chain broken at vote " + verification.firstBrokenVoteId());

        if (!verification.valid()) {
            throw new ConflictException("Vote chain verification failed, results cannot be published");
        }
    }
}
