package com.slecic.slecic_management.performance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PerformanceCriterionRepository extends JpaRepository<PerformanceCriterion, Long> {
    List<PerformanceCriterion> findByPeriodIdOrderBySortOrderAscIdAsc(Long periodId);
    boolean existsByPeriodIdAndCodeIgnoreCase(Long periodId, String code);
    long countByPeriodId(Long periodId);
}
