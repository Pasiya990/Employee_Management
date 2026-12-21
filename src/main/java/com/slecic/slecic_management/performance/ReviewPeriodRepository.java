package com.slecic.slecic_management.performance;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewPeriodRepository extends JpaRepository<ReviewPeriod, Long> {
    boolean existsByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
