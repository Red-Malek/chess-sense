package com.chesssense.backend.repository;

import com.chesssense.backend.entity.SubmittedMove;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmittedMoveRepository extends JpaRepository<SubmittedMove, Long> {
}
