package com.slecic.slecic_management.task;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskStatusHistoryRepository extends JpaRepository<TaskStatusHistory, Long> {
    @EntityGraph(attributePaths = "actor")
    List<TaskStatusHistory> findByTaskIdOrderByChangedAtAscIdAsc(Long taskId);
}
