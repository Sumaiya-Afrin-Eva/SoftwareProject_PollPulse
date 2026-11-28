package com.pollpulse.election;

import java.util.Comparator;
import java.util.List;

import com.pollpulse.candidate.CandidateRepository;
import com.pollpulse.election.state.ElectionStateFactory;
import com.pollpulse.exception.ConflictException;
import com.pollpulse.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PositionService {

    private final PositionRepository positionRepository;
    private final ElectionRepository electionRepository;
    private final CandidateRepository candidateRepository;

    public PositionService(
            PositionRepository positionRepository,
            ElectionRepository electionRepository,
            CandidateRepository candidateRepository) {
        this.positionRepository = positionRepository;
        this.electionRepository = electionRepository;
        this.candidateRepository = candidateRepository;
    }

    @Transactional
    public PositionResponse create(Long electionId, PositionRequest request) {
        Election election = findElection(electionId);
        ensureEditable(election);

        String title = request.title().trim();
        if (positionRepository.existsByElectionIdAndTitleIgnoreCase(electionId, title)) {
            throw new ConflictException("A position with this title already exists in the election");
        }
        Position saved = positionRepository.save(new Position(election, title, request.maxWinnersOrDefault()));
        return PositionResponse.from(saved, 0);
    }

    @Transactional(readOnly = true)
    public List<PositionResponse> list(Long electionId, boolean canManage) {
        Election election = findElection(electionId);
        if (election.getStatus() == ElectionStatus.DRAFT && !canManage) {
            // Same answer as for a missing election, so drafts stay hidden from voters.
            throw new ResourceNotFoundException("Election not found");
        }
        return positionRepository.findByElectionId(electionId).stream()
                .sorted(Comparator.comparing(Position::getId))
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public PositionResponse update(Long id, PositionRequest request) {
        Position position = findPosition(id);
        Election election = position.getElection();
        ensureEditable(election);

        String title = request.title().trim();
        boolean titleChanged = !position.getTitle().equalsIgnoreCase(title);
        if (titleChanged && positionRepository.existsByElectionIdAndTitleIgnoreCase(election.getId(), title)) {
            throw new ConflictException("A position with this title already exists in the election");
        }
        position.setTitle(title);
        position.setMaxWinners(request.maxWinnersOrDefault());
        return toResponse(position);
    }

    @Transactional
    public void delete(Long id) {
        Position position = findPosition(id);
        ensureEditable(position.getElection());
        if (candidateRepository.existsByPositionId(id)) {
            throw new ConflictException("Cannot delete a position that has candidates");
        }
        positionRepository.delete(position);
    }

    private Election findElection(Long electionId) {
        return electionRepository.findById(electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found"));
    }

    private Position findPosition(Long id) {
        return positionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Position not found"));
    }

    private static void ensureEditable(Election election) {
        if (!ElectionStateFactory.forStatus(election.getStatus()).canEdit()) {
            throw new ConflictException("Positions can only be changed while the election is a draft");
        }
    }

    private PositionResponse toResponse(Position position) {
        return PositionResponse.from(position, candidateRepository.findByPositionId(position.getId()).size());
    }
}
