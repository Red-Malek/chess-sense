package com.chesssense.backend.repository;

import com.chesssense.backend.entity.SubmittedLine;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmittedLineRepository extends JpaRepository<SubmittedLine, Long> {
}
