package com.slecic.slecic_management.performance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PerformanceReviewHistoryRepository extends JpaRepository<PerformanceReviewHistory, Long> {
    List<PerformanceReviewHistory> findByReviewIdOrderByOccurredAtAscIdAsc(Long reviewId);
}
