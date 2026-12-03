package com.chesssense.backend.repository;

import com.chesssense.backend.entity.Evaluation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {
    Optional<Evaluation> findBySessionPositionId(Long sessionPositionId);
    boolean existsBySessionPositionId(Long sessionPositionId);
    List<Evaluation> findBySessionPositionTrainingSessionIdOrderBySessionPositionOrderIndexAsc(Long sessionId);
    long countBySessionPositionTrainingSessionId(Long sessionId);
}
