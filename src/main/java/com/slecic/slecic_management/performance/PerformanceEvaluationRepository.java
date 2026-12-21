package com.slecic.slecic_management.performance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PerformanceEvaluationRepository extends JpaRepository<PerformanceEvaluation, Long> {
    List<PerformanceEvaluation> findByReviewIdOrderBySubmittedAtAscIdAsc(Long reviewId);
    boolean existsByReviewIdAndType(Long reviewId, EvaluationType type);
}
