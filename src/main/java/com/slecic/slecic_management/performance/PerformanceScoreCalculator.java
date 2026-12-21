package com.slecic.slecic_management.performance;

import com.slecic.slecic_management.common.exception.InvalidOperation;
import java.math.*;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class PerformanceScoreCalculator {
    public record ScoreInput(Long criterionId, Integer score, String comment) {}
    public record ScoredCriterion(PerformanceCriterion criterion, int score, BigDecimal weight,
        BigDecimal weightedContribution, String comment) {}
    public record Result(BigDecimal overallScore, List<ScoredCriterion> scores) {}

    public Result calculate(List<PerformanceCriterion> criteria, List<ScoreInput> inputs) {
        if (criteria==null || criteria.isEmpty() || inputs==null || inputs.size()!=criteria.size()) {
            throw new InvalidOperation("A score is required for every configured criterion");
        }
        Map<Long,PerformanceCriterion> byId=new HashMap<>(); criteria.forEach(c->byId.put(c.id,c));
        Set<Long> seen=new HashSet<>(); List<ScoredCriterion> result=new ArrayList<>();
        BigDecimal totalWeight=BigDecimal.ZERO, weighted=BigDecimal.ZERO;
        for (ScoreInput input:inputs) {
            if (input==null || input.criterionId()==null || input.score()==null || input.score()<1 || input.score()>5 || !seen.add(input.criterionId())) {
                throw new InvalidOperation("Each criterion must have one score from 1 to 5");
            }
            PerformanceCriterion criterion=byId.get(input.criterionId());
            if (criterion==null) throw new InvalidOperation("Criterion does not belong to this review period");
            BigDecimal contribution=criterion.weightPercent.multiply(BigDecimal.valueOf(input.score())).divide(new BigDecimal("100"),4,RoundingMode.HALF_UP);
            totalWeight=totalWeight.add(criterion.weightPercent); weighted=weighted.add(contribution);
            result.add(new ScoredCriterion(criterion,input.score(),criterion.weightPercent,contribution,input.comment()));
        }
        if (totalWeight.compareTo(new BigDecimal("100.00"))!=0 || seen.size()!=byId.size()) throw new InvalidOperation("Criterion weights must total 100 percent and every criterion must be scored");
        return new Result(weighted.setScale(2,RoundingMode.HALF_UP),List.copyOf(result));
    }
}
