package com.slecic.slecic_management.performance;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PerformanceEvidenceRepository extends JpaRepository<PerformanceEvidence, Long> {
    @EntityGraph(attributePaths = {"task", "project", "document", "recordedBy"})
    List<PerformanceEvidence> findByReviewIdOrderByCreatedAtAscIdAsc(Long reviewId);
}
