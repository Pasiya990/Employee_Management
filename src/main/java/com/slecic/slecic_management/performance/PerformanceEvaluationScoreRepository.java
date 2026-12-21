package com.slecic.slecic_management.performance;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PerformanceEvaluationScoreRepository extends JpaRepository<PerformanceEvaluationScore, Long> {
    @EntityGraph(attributePaths = "criterion")
    List<PerformanceEvaluationScore> findByEvaluationIdOrderByCriterionSortOrderAscCriterionIdAsc(Long evaluationId);
}
