package com.chesssense.backend.mapper;

import com.chesssense.backend.dto.SessionResponse;
import com.chesssense.backend.entity.TrainingSession;

public final class SessionMapper {

    private SessionMapper() {
    }

    public static SessionResponse toResponse(TrainingSession s, int positionCount, int answeredCount) {
        return new SessionResponse(s.getId(), s.getStatus(), s.getRequestedPositionCount(),
            positionCount, answeredCount, s.getCreatedAt(), s.getCompletedAt());
    }
}
