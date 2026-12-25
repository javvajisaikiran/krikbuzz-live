package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Prediction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {
    boolean existsByUserIdAndMatchIdAndInningsAndOverNumber(Long userId, String matchId, long innings, int overNumber);
    Optional<Prediction> findByUserIdAndMatchIdAndInningsAndOverNumber(Long userId, String matchId, long innings, int overNumber);
    List<Prediction> findByMatchIdAndInningsAndOverNumberAndStatus(String matchId, long innings, int overNumber, String status);
    List<Prediction> findByMatchIdAndUserIdOrderByCreatedAtDesc(String matchId, Long userId);
    List<Prediction> findByMatchIdAndStatus(String matchId, String status);
    List<Prediction> findByMatchIdOrderByCreatedAtDesc(String matchId);
}
