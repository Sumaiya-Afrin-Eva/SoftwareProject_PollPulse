package com.pollpulse.election;

/**
 * A check that must pass before an election's results are published, for example
 * that every ballot has been counted. Implementations throw an exception to stop the
 * publication. Implemented by the voting module.
 */
public interface ElectionPublishGuard {

    void verifyBeforePublish(Election election);
}
