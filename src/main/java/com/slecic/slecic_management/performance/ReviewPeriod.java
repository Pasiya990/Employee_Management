package com.slecic.slecic_management.performance;

import com.slecic.slecic_management.security.account.UserAccount;
import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "performance_review_periods")
public class ReviewPeriod {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 150, unique = true) public String name;
    @Column(name = "starts_on", nullable = false) public LocalDate startsOn;
    @Column(name = "ends_on", nullable = false) public LocalDate endsOn;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) public ReviewPeriodStatus status = ReviewPeriodStatus.DRAFT;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_account_id", nullable = false) public UserAccount createdBy;
    @Column(name = "created_at", nullable = false) public LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false) public LocalDateTime updatedAt;
    @PrePersist void onCreate() { createdAt = updatedAt = LocalDateTime.now(); }
    @PreUpdate void onUpdate() { updatedAt = LocalDateTime.now(); }
}
