package com.slecic.slecic_management.performance;

import com.slecic.slecic_management.security.account.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "performance_review_history")
public class PerformanceReviewHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "review_id", nullable = false) public PerformanceReview review;
    @Enumerated(EnumType.STRING) @Column(name = "from_status", length = 30) public PerformanceReviewStatus fromStatus;
    @Enumerated(EnumType.STRING) @Column(name = "to_status", nullable = false, length = 30) public PerformanceReviewStatus toStatus;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "actor_account_id", nullable = false) public UserAccount actor;
    @Column(length = 500) public String details;
    @Column(name = "occurred_at", nullable = false) public LocalDateTime occurredAt;
    @PrePersist void onCreate() { occurredAt = LocalDateTime.now(); }
}
