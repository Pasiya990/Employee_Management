package com.slecic.slecic_management.performance;

import com.slecic.slecic_management.security.account.UserAccount;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "performance_evaluations", uniqueConstraints = @UniqueConstraint(name = "uk_performance_evaluation_type", columnNames = {"review_id", "evaluation_type"}))
public class PerformanceEvaluation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "review_id", nullable = false) public PerformanceReview review;
    @Enumerated(EnumType.STRING) @Column(name = "evaluation_type", nullable = false, length = 20) public EvaluationType type;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "evaluator_account_id", nullable = false) public UserAccount evaluator;
    @Column(name = "overall_score", nullable = false, precision = 4, scale = 2) public BigDecimal overallScore;
    @Column(nullable = false, length = 2000) public String summary;
    @Column(length = 2000) public String strengths;
    @Column(name = "improvement_areas", length = 2000) public String improvementAreas;
    @Column(name = "development_recommendations", length = 2000) public String developmentRecommendations;
    @OneToMany(mappedBy = "evaluation", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY) public List<PerformanceEvaluationScore> scores = new ArrayList<>();
    @Column(name = "submitted_at", nullable = false) public LocalDateTime submittedAt;
    @PrePersist void onCreate() { submittedAt = LocalDateTime.now(); }
}
