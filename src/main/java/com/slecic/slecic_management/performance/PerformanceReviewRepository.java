
package com.slecic.slecic_management.performance;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PerformanceReviewRepository
        extends JpaRepository<PerformanceReview, Long>,
                JpaSpecificationExecutor<PerformanceReview> {

    boolean existsByPeriodIdAndEmployeeId(
        Long periodId,
        Long employeeId
    );

    long countByPeriodIdAndStatusNot(
        Long periodId,
        PerformanceReviewStatus status
    );

    @EntityGraph(attributePaths = {
        "period",
        "employee",
        "department",
        "createdBy"
    })
    Optional<PerformanceReview> findDetailedById(Long id);

    @EntityGraph(attributePaths = { "period", "employee", "department" })
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from PerformanceReview r where r.id = :id")
    Optional<PerformanceReview> findByIdForUpdate(
        @Param("id") Long id
    );
    @Query("""
    select r.period.id
    from PerformanceReview r
    where r.id = :id
    """)
    Optional<Long> findPeriodIdByReviewId(@Param("id") Long id);
}
