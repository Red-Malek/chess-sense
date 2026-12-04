package com.chesssense.backend.service;

import com.chesssense.backend.dto.PositionAdminResponse;
import com.chesssense.backend.dto.PositionPlayResponse;
import com.chesssense.backend.dto.PositionRequest;
import com.chesssense.backend.dto.ProvenanceRequest;
import com.chesssense.backend.entity.VerificationStatus;
import com.chesssense.backend.entity.Category;
import com.chesssense.backend.entity.Position;
import com.chesssense.backend.entity.PositionReferenceLine;
import com.chesssense.backend.exception.BadRequestException;
import com.chesssense.backend.exception.ConflictException;
import com.chesssense.backend.exception.ResourceNotFoundException;
import com.chesssense.backend.mapper.PositionMapper;
import com.chesssense.backend.repository.CategoryRepository;
import com.chesssense.backend.repository.PositionRepository;
import com.chesssense.backend.repository.SessionPositionRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PositionService {

    private final PositionRepository positions;
    private final CategoryRepository categories;
    private final SessionPositionRepository sessionPositions;
    private final CalculationLineService lines;

    public PositionService(PositionRepository positions, CategoryRepository categories,
                           SessionPositionRepository sessionPositions, CalculationLineService lines) {
        this.positions = positions;
        this.categories = categories;
        this.sessionPositions = sessionPositions;
        this.lines = lines;
    }

    // ---- player view: never contains reference data

    public List<PositionPlayResponse> listForPlay() {
        return positions.findAll().stream().map(PositionMapper::toPlay).toList();
    }

    public PositionPlayResponse getForPlay(Long id) {
        return PositionMapper.toPlay(get(id));
    }

    // ---- administrator view

    public List<PositionAdminResponse> listForAdmin() {
        return positions.findAll().stream().map(PositionMapper::toAdmin).toList();
    }

    public PositionAdminResponse getForAdmin(Long id) {
        return PositionMapper.toAdmin(get(id));
    }

    @Transactional
    public PositionAdminResponse create(PositionRequest request) {
        String fen = request.fen().trim();
        if (positions.existsByFen(fen)) {
            throw new ConflictException("A position with this FEN already exists");
        }
        Position position = new Position();
        List<PositionReferenceLine> referenceLines = lines.buildReferenceLines(fen, request.referenceLines());
        apply(position, request, fen);
        referenceLines.forEach(position::addReferenceLine);
        return PositionMapper.toAdmin(positions.save(position));
    }

    @Transactional
    public PositionAdminResponse update(Long id, PositionRequest request) {
        Position position = get(id);
        String fen = request.fen().trim();
        if (positions.existsByFenAndIdNot(fen, id)) {
            throw new ConflictException("A position with this FEN already exists");
        }
        List<PositionReferenceLine> referenceLines = lines.buildReferenceLines(fen, request.referenceLines());
        apply(position, request, fen);
        replaceReferenceLinesIfChanged(position, referenceLines);
        return PositionMapper.toAdmin(positions.save(position));
    }

    @Transactional
    public void delete(Long id) {
        Position position = get(id);
        if (sessionPositions.existsByPositionId(id)) {
            throw new ConflictException("Position is part of training sessions and cannot be deleted");
        }
        positions.delete(position);
    }

    private void apply(Position position, PositionRequest request, String fen) {
        position.setFen(fen);
        position.setDifficulty(request.difficulty());
        position.setGamePhase(request.gamePhase());
        position.setCorrectVerdict(request.correctVerdict());
        position.setExplanation(request.explanation().trim());
        position.setCategories(resolveCategories(request.categoryIds()));
        if (request.provenance() != null) {
            applyProvenance(position, request.provenance());
        }
    }

    /** Source and verification fields; also used by the import. */
    static void applyProvenance(Position position, ProvenanceRequest p) {
        position.setSource(p.source() == null || p.source().isBlank() ? "manual" : p.source().trim());
        position.setSourceUrl(blankToNull(p.sourceUrl()));
        position.setLicense(blankToNull(p.license()));
        position.setVerificationStatus(p.verificationStatus() == null
            ? VerificationStatus.UNVERIFIED : p.verificationStatus());
        position.setVerificationNotes(blankToNull(p.verificationNotes()));
        position.setEngineName(blankToNull(p.engineName()));
        position.setEngineDepth(p.engineDepth());
        position.setEngineEvalCp(p.engineEvalCp());
        position.setEngineMate(p.engineMate());
        position.setEnginePv(blankToNull(p.enginePv()));
        if ((p.engineEvalCp() != null || p.engineMate() != null) && position.getEngineName() == null) {
            throw new BadRequestException("An engine score needs the engine name");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /**
     * Keeps the stored lines (and therefore evaluations' links to them) when nothing changed.
     * Otherwise deletes the old lines first and flushes, so the unique (position, line_index)
     * constraint is never violated by Hibernate's insert-before-delete ordering.
     */
    private void replaceReferenceLinesIfChanged(Position position, List<PositionReferenceLine> replacement) {
        List<List<String>> current = position.getReferenceLines().stream()
            .sorted(java.util.Comparator.comparingInt(PositionReferenceLine::getLineIndex))
            .map(PositionReferenceLine::uciMoves).toList();
        List<List<String>> wanted = replacement.stream().map(PositionReferenceLine::uciMoves).toList();
        List<String> currentComments = position.getReferenceLines().stream()
            .sorted(java.util.Comparator.comparingInt(PositionReferenceLine::getLineIndex))
            .map(PositionReferenceLine::getComment).toList();
        List<String> wantedComments = replacement.stream().map(PositionReferenceLine::getComment).toList();
        if (current.equals(wanted) && currentComments.equals(wantedComments)) {
            return;
        }
        position.getReferenceLines().clear();
        positions.saveAndFlush(position);
        replacement.forEach(position::addReferenceLine);
    }

    private Set<Category> resolveCategories(Set<Long> ids) {
        List<Category> found = categories.findAllById(ids);
        if (found.size() != ids.size()) {
            throw new BadRequestException("One or more category ids do not exist");
        }
        return new HashSet<>(found);
    }

    private Position get(Long id) {
        return positions.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Position " + id + " not found"));
    }
}
