package com.chesssense.backend.repository;

import com.chesssense.backend.entity.Position;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PositionRepository extends JpaRepository<Position, Long> {
    boolean existsByFen(String fen);
    boolean existsByFenAndIdNot(String fen, Long id);
    boolean existsByCategoriesId(Long categoryId);

    @Override
    @EntityGraph(attributePaths = "categories")
    List<Position> findAll();

    @Override
    @EntityGraph(attributePaths = "categories")
    Optional<Position> findById(Long id);
}
