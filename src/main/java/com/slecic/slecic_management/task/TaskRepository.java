package com.slecic.slecic_management.task;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {
    boolean existsByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    @EntityGraph(attributePaths = {"project", "project.participatingDepartments", "ownerDepartment", "assigneeLinks", "assigneeLinks.employee", "collaboratingDepartments", "taskLead", "approvedBy"})
    Optional<Task> findDetailedById(Long id);
}
