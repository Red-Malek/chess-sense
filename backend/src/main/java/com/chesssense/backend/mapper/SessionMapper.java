package com.chesssense.backend.mapper;

import com.chesssense.backend.dto.SessionConfiguration;
import com.chesssense.backend.dto.SessionResponse;
import com.chesssense.backend.entity.Category;
import com.chesssense.backend.entity.TrainingSession;
import java.util.Comparator;

public final class SessionMapper {

    private SessionMapper() {
    }

    public static SessionResponse toResponse(TrainingSession s, int positionCount, int answeredCount) {
        return new SessionResponse(s.getId(), s.getStatus(), s.getRequestedPositionCount(),
            positionCount, answeredCount, s.getCreatedAt(), s.getCompletedAt(), configuration(s));
    }

    public static SessionConfiguration configuration(TrainingSession s) {
        return new SessionConfiguration(
            s.getCategoryFilter().stream()
                .sorted(Comparator.comparing(Category::getName))
                .map(CategoryMapper::toResponse)
                .toList(),
            s.getDifficultyFilter(), s.getGamePhaseFilter());
    }
}
