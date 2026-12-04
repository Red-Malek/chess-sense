package com.chesssense.backend.repository;

import com.chesssense.backend.entity.Evaluation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    /** All evaluations of one player with their position and session, for analytics. */
    @Query("""
        select e from Evaluation e
        join fetch e.sessionPosition sp
        join fetch sp.position p
        join fetch sp.trainingSession s
        where s.user.id = :userId
        order by e.submittedAt asc
        """)
    List<Evaluation> findAllForUser(@Param("userId") Long userId);
}
