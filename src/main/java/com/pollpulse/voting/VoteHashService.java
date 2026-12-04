package com.pollpulse.voting;

import java.time.LocalDateTime;

import com.pollpulse.audit.HashUtil;

/**
 * The recomputable link between two votes.
 *
 * <p>The hash covers the previous hash plus the election, position, candidate and
 * timestamp joined with a pipe. There is no random nonce on purpose: anyone can
 * rebuild the chain from the stored columns and detect a changed row.
 */
public final class VoteHashService {

    private VoteHashService() {
    }

    public static String compute(
            String previousHash,
            Long electionId,
            Long positionId,
            Long candidateId,
            LocalDateTime castAt) {
        String payload = previousHash + "|" + electionId + "|" + positionId + "|" + candidateId + "|" + castAt;
        return HashUtil.sha256Hex(payload);
    }
}
