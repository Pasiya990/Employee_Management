package com.slecic.slecic_management.performance;

import com.slecic.slecic_management.security.account.UserAccount;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "performance_objectives")
public class PerformanceObjective {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "review_id", nullable = false) public PerformanceReview review;
    @Column(nullable = false, length = 200) public String name;
    @Column(length = 2000) public String description;
    @Column(nullable = false, length = 150) public String measure;
    @Column(name = "target_value", nullable = false, precision = 15, scale = 4) public BigDecimal targetValue;
    @Column(name = "current_value", nullable = false, precision = 15, scale = 4) public BigDecimal currentValue;
    @Column(nullable = false, length = 50) public String unit;
    @Column(name = "progress_percent", nullable = false, precision = 5, scale = 2) public BigDecimal progressPercent;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) public ObjectiveStatus status;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "created_by_account_id", nullable = false) public UserAccount createdBy;
    @Column(name = "created_at", nullable = false) public LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false) public LocalDateTime updatedAt;
    @PrePersist void onCreate() { createdAt = updatedAt = LocalDateTime.now(); }
    @PreUpdate void onUpdate() { updatedAt = LocalDateTime.now(); }
}
