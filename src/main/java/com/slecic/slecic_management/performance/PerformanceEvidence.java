package com.slecic.slecic_management.performance;

import com.slecic.slecic_management.project.Project;
import com.slecic.slecic_management.document.Document;
import com.slecic.slecic_management.security.account.UserAccount;
import com.slecic.slecic_management.task.Task;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "performance_evidence")
public class PerformanceEvidence {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "review_id", nullable = false) public PerformanceReview review;
    @Enumerated(EnumType.STRING) @Column(name = "evidence_type", nullable = false, length = 20) public PerformanceEvidenceType type;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "task_id") public Task task;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "project_id") public Project project;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "document_id") public Document document;
    @Column(nullable = false, length = 2000) public String contribution;
    @Column(name = "complexity_context", length = 1000) public String complexityContext;
    @Column(name = "responsibility_context", length = 1000) public String responsibilityContext;
    @Column(name = "outcome_context", length = 1000) public String outcomeContext;
    @Column(name = "delivery_context", length = 1000) public String deliveryContext;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "recorded_by_account_id", nullable = false) public UserAccount recordedBy;
    @Column(name = "created_at", nullable = false) public LocalDateTime createdAt;
    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); }
}
