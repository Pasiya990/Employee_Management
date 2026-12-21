package com.slecic.slecic_management.performance;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PerformanceReviewRepository extends JpaRepository<PerformanceReview, Long>, JpaSpecificationExecutor<PerformanceReview> {
    boolean existsByPeriodIdAndEmployeeId(Long periodId, Long employeeId);
    long countByPeriodIdAndStatusNot(Long periodId, PerformanceReviewStatus status);
    @EntityGraph(attributePaths = {"period", "employee", "department", "createdBy"})
    Optional<PerformanceReview> findDetailedById(Long id);
}
