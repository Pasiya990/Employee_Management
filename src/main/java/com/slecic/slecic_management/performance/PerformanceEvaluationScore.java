package com.slecic.slecic_management.performance;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "performance_evaluation_scores", uniqueConstraints = @UniqueConstraint(name = "uk_performance_score_criterion", columnNames = {"evaluation_id", "criterion_id"}))
public class PerformanceEvaluationScore {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "evaluation_id", nullable = false) public PerformanceEvaluation evaluation;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "criterion_id", nullable = false) public PerformanceCriterion criterion;
    @Column(nullable = false) public int score;
    @Column(name = "weight_snapshot", nullable = false, precision = 5, scale = 2) public BigDecimal weightSnapshot;
    @Column(name = "weighted_contribution", nullable = false, precision = 7, scale = 4) public BigDecimal weightedContribution;
    @Column(length = 1000) public String comment;
}
