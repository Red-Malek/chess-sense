package com.chesssense.backend.repository;

import com.chesssense.backend.entity.Evaluation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {
    Optional<Evaluation> findBySessionPositionId(Long sessionPositionId);
    boolean existsBySessionPositionId(Long sessionPositionId);
    List<Evaluation> findBySessionPositionTrainingSessionIdOrderBySessionPositionOrderIndexAsc(Long sessionId);
    long countBySessionPositionTrainingSessionId(Long sessionId);

    /** Evaluations whose line matched a reference line although the verdict was wrong. */
    @Query("""
        select e from Evaluation e
        join fetch e.sessionPosition sp
        join fetch sp.position p
        where e.lineStatus = com.chesssense.backend.entity.LineStatus.ACCEPTED
          and e.userVerdict <> p.correctVerdict
        order by e.submittedAt desc
        """)
    List<Evaluation> findAcceptedLinesWithWrongVerdict();
}
