package com.slecic.slecic_management.performance;

import static org.junit.jupiter.api.Assertions.*;

import com.slecic.slecic_management.common.exception.InvalidOperation;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class PerformanceScoreCalculatorTest {
    private final PerformanceScoreCalculator calculator=new PerformanceScoreCalculator();

    @Test void returnsExplainableWeightedScoreAndContributions() {
        PerformanceCriterion delivery=criterion(1,"60.00");
        PerformanceCriterion quality=criterion(2,"40.00");

        var result=calculator.calculate(List.of(delivery,quality),List.of(
            new PerformanceScoreCalculator.ScoreInput(1L,4,"met agreed delivery with dependencies"),
            new PerformanceScoreCalculator.ScoreInput(2L,3,"quality evidence recorded")));

        assertEquals(new BigDecimal("3.60"),result.overallScore());
        assertEquals(new BigDecimal("2.4000"),result.scores().getFirst().weightedContribution());
        assertEquals(new BigDecimal("1.2000"),result.scores().get(1).weightedContribution());
    }

    @Test void rejectsMissingDuplicateInvalidAndForeignCriteria() {
        PerformanceCriterion criterion=criterion(1,"100.00");
        assertThrows(InvalidOperation.class,()->calculator.calculate(List.of(criterion),List.of()));
        assertThrows(InvalidOperation.class,()->calculator.calculate(List.of(criterion),List.of(
            new PerformanceScoreCalculator.ScoreInput(1L,3,null),new PerformanceScoreCalculator.ScoreInput(1L,4,null))));
        assertThrows(InvalidOperation.class,()->calculator.calculate(List.of(criterion),List.of(new PerformanceScoreCalculator.ScoreInput(1L,6,null))));
        assertThrows(InvalidOperation.class,()->calculator.calculate(List.of(criterion),List.of(new PerformanceScoreCalculator.ScoreInput(2L,4,null))));
    }

    private PerformanceCriterion criterion(long id,String weight) {
        PerformanceCriterion c=new PerformanceCriterion(); c.id=id; c.weightPercent=new BigDecimal(weight); return c;
    }
}
