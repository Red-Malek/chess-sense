package com.chesssense.backend.repository;

import com.chesssense.backend.entity.Position;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PositionRepository extends JpaRepository<Position, Long> {
    boolean existsByFen(String fen);
}
