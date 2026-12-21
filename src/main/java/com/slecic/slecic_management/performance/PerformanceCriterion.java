package com.slecic.slecic_management.performance;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "performance_criteria", uniqueConstraints = @UniqueConstraint(name = "uk_performance_criteria_code", columnNames = {"period_id", "code"}))
public class PerformanceCriterion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "period_id", nullable = false) public ReviewPeriod period;
    @Column(nullable = false, length = 50) public String code;
    @Column(nullable = false, length = 150) public String name;
    @Column(length = 1000) public String description;
    @Column(name = "weight_percent", nullable = false, precision = 5, scale = 2) public BigDecimal weightPercent;
    @Column(name = "sort_order", nullable = false) public int sortOrder;
    @Column(name = "created_at", nullable = false) public LocalDateTime createdAt;
    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); }
}
