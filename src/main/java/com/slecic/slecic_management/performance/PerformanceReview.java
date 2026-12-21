package com.slecic.slecic_management.performance;

import com.slecic.slecic_management.department.Department;
import com.slecic.slecic_management.employee.Employee;
import com.slecic.slecic_management.security.account.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "performance_reviews", uniqueConstraints = @UniqueConstraint(name = "uk_performance_review_employee_period", columnNames = {"period_id", "employee_id"}))
public class PerformanceReview {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "period_id", nullable = false) public ReviewPeriod period;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "employee_id", nullable = false) public Employee employee;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "department_id", nullable = false) public Department department;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) public PerformanceReviewStatus status = PerformanceReviewStatus.DRAFT;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_account_id", nullable = false) public UserAccount createdBy;
    @OneToMany(mappedBy = "review", fetch = FetchType.LAZY) public List<PerformanceEvaluation> evaluations = new ArrayList<>();
    @OneToMany(mappedBy = "review", fetch = FetchType.LAZY) public List<PerformanceObjective> objectives = new ArrayList<>();
    @OneToMany(mappedBy = "review", fetch = FetchType.LAZY) public List<PerformanceEvidence> evidence = new ArrayList<>();
    @Column(name = "created_at", nullable = false) public LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false) public LocalDateTime updatedAt;
    @PrePersist void onCreate() { createdAt = updatedAt = LocalDateTime.now(); }
    @PreUpdate void onUpdate() { updatedAt = LocalDateTime.now(); }
}
