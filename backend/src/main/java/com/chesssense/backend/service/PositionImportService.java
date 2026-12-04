package com.chesssense.backend.service;

import com.chesssense.backend.chess.Board;
import com.chesssense.backend.dto.PositionImportItem;
import com.chesssense.backend.dto.PositionImportReport;
import com.chesssense.backend.dto.PositionImportRequest;
import com.chesssense.backend.entity.Category;
import com.chesssense.backend.entity.Position;
import com.chesssense.backend.entity.PositionReferenceLine;
import com.chesssense.backend.exception.BadRequestException;
import com.chesssense.backend.exception.ImportValidationException;
import com.chesssense.backend.repository.CategoryRepository;
import com.chesssense.backend.repository.PositionRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Imports curated positions. Every item is checked first (playable FEN, legal reference lines,
 * known categories, no duplicates inside the file); if anything is wrong nothing is written.
 * Positions whose FEN already exists are skipped and reported: existing data is never overwritten.
 */
@Service
public class PositionImportService {

    private final PositionRepository positions;
    private final CategoryRepository categories;
    private final CalculationLineService lines;

    public PositionImportService(PositionRepository positions, CategoryRepository categories,
                                 CalculationLineService lines) {
        this.positions = positions;
        this.categories = categories;
        this.lines = lines;
    }

    @Transactional
    public PositionImportReport importPositions(PositionImportRequest request) {
        List<String> problems = new ArrayList<>();
        Map<String, Category> categoryByName = new HashMap<>();
        Set<String> seenFens = new HashSet<>();
        List<Position> toCreate = new ArrayList<>();
        List<String> skipped = new ArrayList<>();

        for (int i = 0; i < request.positions().size(); i++) {
            PositionImportItem item = request.positions().get(i);
            String label = "Item " + (i + 1);
            String fen = item.fen().trim();
            try {
                Board.fromFen(fen);
            } catch (IllegalArgumentException e) {
                problems.add(label + ": FEN is not a playable position (" + e.getMessage() + ")");
                continue;
            }
            if (!seenFens.add(fen)) {
                problems.add(label + ": duplicate FEN inside the import file");
                continue;
            }
            Set<Category> resolved = new HashSet<>();
            for (String name : item.categories()) {
                Category c = categoryByName.computeIfAbsent(name.trim().toLowerCase(),
                    k -> categories.findByNameIgnoreCase(name.trim()).orElse(null));
                if (c == null) {
                    problems.add(label + ": unknown category '" + name + "'");
                } else {
                    resolved.add(c);
                }
            }
            List<PositionReferenceLine> referenceLines;
            try {
                referenceLines = lines.buildReferenceLines(fen, item.referenceLines());
            } catch (BadRequestException e) {
                problems.add(label + ": " + e.getMessage());
                continue;
            }
            if (positions.existsByFen(fen)) {
                skipped.add(fen);
                continue;
            }
            Position p = new Position();
            p.setFen(fen);
            p.setDifficulty(item.difficulty());
            p.setGamePhase(item.gamePhase());
            p.setCorrectVerdict(item.correctVerdict());
            p.setExplanation(item.explanation().trim());
            p.setCategories(resolved);
            try {
                PositionService.applyProvenance(p, item.provenance());
            } catch (BadRequestException e) {
                problems.add(label + ": " + e.getMessage());
                continue;
            }
            referenceLines.forEach(p::addReferenceLine);
            toCreate.add(p);
        }

        if (!problems.isEmpty()) {
            throw new ImportValidationException(problems);
        }
        positions.saveAll(toCreate);
        return new PositionImportReport(toCreate.size(), skipped.size(), skipped);
    }
}
