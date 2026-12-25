package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Ball;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface BallRepository extends JpaRepository<Ball, Long> {
    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, long sinceSeq);
    List<Ball> findByMatchIdAndInningsOrderBySeqAsc(String matchId, long innings);
    List<Ball> findByMatchIdAndInningsAndOverNumberOrderBySeqAsc(String matchId, long innings, int overNumber);
    List<Ball> findTop12ByMatchIdOrderBySeqDesc(String matchId);
    Optional<Ball> findTopByMatchIdOrderBySeqDesc(String matchId);
    Optional<Ball> findByMatchIdAndSeq(String matchId, long seq);
    boolean existsByMatchIdAndInningsAndOverNumber(String matchId, long innings, int overNumber);
    @Query("SELECT COALESCE(MAX(b.seq), 0) FROM Ball b WHERE b.matchId = :matchId")
    long findMaxSeqByMatchId(@Param("matchId") String matchId);
    long countByMatchIdAndCommentaryStatus(String matchId, String status);
}
