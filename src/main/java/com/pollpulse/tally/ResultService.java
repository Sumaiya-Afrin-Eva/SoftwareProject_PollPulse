package com.pollpulse.tally;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.pollpulse.candidate.Candidate;
import com.pollpulse.candidate.CandidateRepository;
import com.pollpulse.candidate.CandidateStatus;
import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.election.Position;
import com.pollpulse.election.PositionRepository;
import com.pollpulse.election.state.ElectionState;
import com.pollpulse.election.state.ElectionStateFactory;
import com.pollpulse.exception.ForbiddenOperationException;
import com.pollpulse.exception.ResourceNotFoundException;
import com.pollpulse.voting.VoteRepository;
import com.pollpulse.voting.VoterRegistryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Counts an election's ballots and reports turnout.
 *
 * <p>The visibility rules belong to the election's state, and the counting rule to a
 * {@link TallyStrategy}; this service only gathers data and delegates.
 */
@Service
public class ResultService {

    private static final String UNSPECIFIED_GROUP = "Unspecified";

    private final ElectionRepository electionRepository;
    private final PositionRepository positionRepository;
    private final CandidateRepository candidateRepository;
    private final VoteRepository voteRepository;
    private final VoterRegistryRepository voterRegistryRepository;

    public ResultService(
            ElectionRepository electionRepository,
            PositionRepository positionRepository,
            CandidateRepository candidateRepository,
            VoteRepository voteRepository,
            VoterRegistryRepository voterRegistryRepository) {
        this.electionRepository = electionRepository;
        this.positionRepository = positionRepository;
        this.candidateRepository = candidateRepository;
        this.voteRepository = voteRepository;
        this.voterRegistryRepository = voterRegistryRepository;
    }

    /** Results are visible only in a state that allows them for this caller. */
    @Transactional(readOnly = true)
    public ElectionResultResponse results(Long electionId, boolean canManage) {
        Election election = electionRepository.findById(electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found"));

        ElectionState state = ElectionStateFactory.forStatus(election.getStatus());
        boolean visible = canManage ? state.canViewResultsAsManager() : state.canViewResultsAsVoter();
        if (!visible) {
            throw new ForbiddenOperationException("Results are not available yet");
        }

        long registered = voterRegistryRepository.countByElectionId(electionId);
        long voted = voterRegistryRepository.countByElectionIdAndHasVotedTrue(electionId);
        TallyStrategy strategy = TallyStrategyFactory.forBallotType(election.getBallotType());

        List<TallyResult> positions = positionRepository.findByElectionId(electionId).stream()
                .map(position -> tally(strategy, position, voted))
                .toList();

        return new ElectionResultResponse(
                election.getId(),
                election.getTitle(),
                election.getStatus(),
                positions,
                registered,
                voted);
    }

    /** Registered, voted and the department and batch breakdown. */
    @Transactional(readOnly = true)
    public TurnoutResponse turnout(Long electionId) {
        if (!electionRepository.existsById(electionId)) {
            throw new ResourceNotFoundException("Election not found");
        }

        long registered = voterRegistryRepository.countByElectionId(electionId);
        long voted = voterRegistryRepository.countByElectionIdAndHasVotedTrue(electionId);
        double percentage = registered == 0
                ? 0
                : Math.round(voted * 10_000.0 / registered) / 100.0;

        return new TurnoutResponse(
                registered,
                voted,
                percentage,
                toGroups(voterRegistryRepository.countTurnoutByDepartment(electionId)),
                toGroups(voterRegistryRepository.countTurnoutByBatch(electionId)));
    }

    private TallyResult tally(TallyStrategy strategy, Position position, long voted) {
        List<Candidate> approved = candidateRepository
                .findByPositionIdAndStatus(position.getId(), CandidateStatus.APPROVED);

        long[] counts = new long[approved.size()];
        long totalVotes = 0;
        for (int index = 0; index < approved.size(); index++) {
            counts[index] = voteRepository
                    .countByPositionIdAndCandidateId(position.getId(), approved.get(index).getId());
            totalVotes += counts[index];
        }

        List<CandidateTally> tallies = new ArrayList<>(approved.size());
        for (int index = 0; index < approved.size(); index++) {
            Candidate candidate = approved.get(index);
            tallies.add(new CandidateTally(
                    candidate.getId(),
                    candidate.getUser().getName(),
                    counts[index],
                    percentage(counts[index], totalVotes)));
        }

        return strategy.tally(position, tallies, voted);
    }

    private static double percentage(long votes, long totalVotes) {
        if (totalVotes == 0) {
            return 0;
        }
        return Math.round(votes * 10_000.0 / totalVotes) / 100.0;
    }

    private static Map<String, TurnoutGroup> toGroups(
            List<VoterRegistryRepository.GroupCount> counts) {
        Map<String, TurnoutGroup> groups = new TreeMap<>();
        for (VoterRegistryRepository.GroupCount count : counts) {
            String label = count.getLabel();
            String key = label == null || label.isBlank() ? UNSPECIFIED_GROUP : label;
            groups.put(key, new TurnoutGroup(count.getRegistered(), count.getVoted()));
        }
        return groups;
    }
}
