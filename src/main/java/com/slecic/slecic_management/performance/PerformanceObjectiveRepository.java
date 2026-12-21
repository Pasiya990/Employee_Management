package com.slecic.slecic_management.performance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PerformanceObjectiveRepository extends JpaRepository<PerformanceObjective, Long> {
    List<PerformanceObjective> findByReviewIdOrderByIdAsc(Long reviewId);
}
