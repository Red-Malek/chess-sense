package com.chesssense.backend.repository;

import com.chesssense.backend.entity.SessionStatus;
import com.chesssense.backend.entity.TrainingSession;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrainingSessionRepository extends JpaRepository<TrainingSession, Long> {
    List<TrainingSession> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<TrainingSession> findByIdAndUserId(Long id, Long userId);
    long countByUserIdAndStatus(Long userId, SessionStatus status);
}
