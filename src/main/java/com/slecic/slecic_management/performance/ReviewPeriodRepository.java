
package com.slecic.slecic_management.performance;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewPeriodRepository extends JpaRepository<ReviewPeriod, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    /**
     * Locks the review-period row until the current transaction completes.
     * All period configuration and lifecycle updates should use this method.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ReviewPeriod p where p.id = :id")
    Optional<ReviewPeriod> findByIdForUpdate(@Param("id") Long id);
}
