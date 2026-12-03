package com.chesssense.backend.repository;

import com.chesssense.backend.entity.SessionPosition;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SessionPositionRepository extends JpaRepository<SessionPosition, Long> {
    List<SessionPosition> findByTrainingSessionIdOrderByOrderIndexAsc(Long trainingSessionId);
    Optional<SessionPosition> findByTrainingSessionIdAndOrderIndex(Long trainingSessionId, int orderIndex);
    boolean existsByPositionId(Long positionId);
    long countByTrainingSessionId(Long trainingSessionId);
}
