package com.chesssense.backend.service;

import com.chesssense.backend.entity.Difficulty;
import com.chesssense.backend.entity.GamePhase;
import com.chesssense.backend.entity.Position;
import com.chesssense.backend.repository.PositionRepository;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Single source of truth for "which positions match these filters".
 * Session creation uses it, and an availability endpoint should delegate to it,
 * so counts and selection can never disagree. Null/empty filter = unrestricted;
 * several categories match with OR. Result is distinct and sorted by id.
 */
@Component
@Transactional(readOnly = true)
public class EligiblePositions {

    private final PositionRepository positions;

    public EligiblePositions(PositionRepository positions) {
        this.positions = positions;
    }

    public List<Position> find(Set<Long> categoryIds, Difficulty difficulty, GamePhase gamePhase) {
        boolean anyCategory = categoryIds == null || categoryIds.isEmpty();
        Map<Long, Position> byId = new LinkedHashMap<>();
        for (Position p : positions.findAll()) {
            if (difficulty != null && p.getDifficulty() != difficulty) continue;
            if (gamePhase != null && p.getGamePhase() != gamePhase) continue;
            if (!anyCategory && p.getCategories().stream().noneMatch(c -> categoryIds.contains(c.getId()))) {
                continue;
            }
            byId.putIfAbsent(p.getId(), p);
        }
        return byId.values().stream().sorted(Comparator.comparing(Position::getId)).toList();
    }
}
