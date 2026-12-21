package com.slecic.slecic_management.task;

import com.slecic.slecic_management.employee.Employee;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "task_assignees", uniqueConstraints =
    @UniqueConstraint(name = "uk_task_assignee", columnNames = {"task_id", "employee_id"}))
public class TaskAssignee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    public Task task;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    public Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assigned_by_employee_id", nullable = false)
    public Employee assignedBy;

    @Column(name = "assigned_at", nullable = false)
    public LocalDateTime assignedAt;

    @PrePersist
    void onCreate() { assignedAt = LocalDateTime.now(); }
}
