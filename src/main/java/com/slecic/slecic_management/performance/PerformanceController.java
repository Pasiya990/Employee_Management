package com.slecic.slecic_management.performance;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/v1/performance")
public class PerformanceController {
    private final PerformanceService performance;
    public PerformanceController(PerformanceService performance) { this.performance=performance; }

    @GetMapping("/periods")
    @PreAuthorize("hasAuthority('PERFORMANCE_VIEW')")
    public List<PerformanceService.PeriodView> periods() { return performance.periods(); }

    @PostMapping("/periods")
    @PreAuthorize("hasAuthority('PERFORMANCE_MANAGE')")
    public PerformanceService.PeriodView createPeriod(@Valid @RequestBody PerformanceService.PeriodRequest request) { return performance.createPeriod(request); }

    @PutMapping("/periods/{periodId}")
    @PreAuthorize("hasAuthority('PERFORMANCE_MANAGE')")
    public PerformanceService.PeriodView updatePeriod(@PathVariable Long periodId,@Valid @RequestBody PerformanceService.PeriodRequest request) { return performance.updatePeriod(periodId,request); }

    @PostMapping("/periods/{periodId}/open")
    @PreAuthorize("hasAuthority('PERFORMANCE_MANAGE')")
    public PerformanceService.PeriodView openPeriod(@PathVariable Long periodId) { return performance.openPeriod(periodId); }

    @PostMapping("/periods/{periodId}/close")
    @PreAuthorize("hasAuthority('PERFORMANCE_MANAGE')")
    public PerformanceService.PeriodView closePeriod(@PathVariable Long periodId) { return performance.closePeriod(periodId); }

    @PostMapping("/periods/{periodId}/criteria")
    @PreAuthorize("hasAuthority('PERFORMANCE_MANAGE')")
    public PerformanceService.CriterionView addCriterion(@PathVariable Long periodId,@Valid @RequestBody PerformanceService.CriterionRequest request) { return performance.addCriterion(periodId,request); }

    @PutMapping("/periods/{periodId}/criteria/{criterionId}")
    @PreAuthorize("hasAuthority('PERFORMANCE_MANAGE')")
    public PerformanceService.CriterionView updateCriterion(@PathVariable Long periodId,@PathVariable Long criterionId,@Valid @RequestBody PerformanceService.CriterionRequest request) { return performance.updateCriterion(periodId,criterionId,request); }

    @DeleteMapping("/periods/{periodId}/criteria/{criterionId}")
    @PreAuthorize("hasAuthority('PERFORMANCE_MANAGE')")
    public void deleteCriterion(@PathVariable Long periodId,@PathVariable Long criterionId) { performance.deleteCriterion(periodId,criterionId); }

    @GetMapping("/reviews")
    @PreAuthorize("hasAuthority('PERFORMANCE_VIEW')")
    public Page<PerformanceService.ReviewView> reviews(@RequestParam(required=false) Long periodId,
        @RequestParam(required=false) PerformanceReviewStatus status,@RequestParam(required=false) Long departmentId,
        @RequestParam(required=false) String search,@RequestParam(defaultValue="0") @Min(0) int page,
        @RequestParam(defaultValue="20") @Min(1) @Max(100) int size) {
        return performance.listReviews(periodId,status,departmentId,search,page,size);
    }

    @PostMapping("/reviews")
    @PreAuthorize("hasAuthority('PERFORMANCE_EVALUATE')")
    public PerformanceService.ReviewView createReview(@Valid @RequestBody PerformanceService.CreateReviewRequest request) { return performance.createReview(request); }

    @GetMapping("/reviews/{reviewId}")
    @PreAuthorize("hasAuthority('PERFORMANCE_VIEW')")
    public PerformanceService.ReviewView getReview(@PathVariable Long reviewId) { return performance.getReview(reviewId); }

    @PostMapping("/reviews/{reviewId}/self-assessment")
    @PreAuthorize("hasAuthority('PERFORMANCE_SELF_ASSESS')")
    public PerformanceService.EvaluationView selfAssessment(@PathVariable Long reviewId,@Valid @RequestBody PerformanceService.EvaluationRequest request) { return performance.submitSelfAssessment(reviewId,request); }

    @PostMapping("/reviews/{reviewId}/evaluation")
    @PreAuthorize("hasAuthority('PERFORMANCE_EVALUATE')")
    public PerformanceService.EvaluationView evaluate(@PathVariable Long reviewId,@Valid @RequestBody PerformanceService.EvaluationRequest request) { return performance.evaluate(reviewId,request); }

    @PostMapping("/reviews/{reviewId}/approve")
    @PreAuthorize("hasAuthority('PERFORMANCE_APPROVE')")
    public PerformanceService.ReviewView approve(@PathVariable Long reviewId) { return performance.approve(reviewId); }

    @PostMapping("/reviews/{reviewId}/objectives")
    @PreAuthorize("hasAuthority('PERFORMANCE_SELF_ASSESS') or hasAuthority('PERFORMANCE_EVALUATE')")
    public PerformanceService.ObjectiveView addObjective(@PathVariable Long reviewId,@Valid @RequestBody PerformanceService.ObjectiveRequest request) { return performance.addObjective(reviewId,request); }

    @PutMapping("/reviews/{reviewId}/objectives/{objectiveId}")
    @PreAuthorize("hasAuthority('PERFORMANCE_SELF_ASSESS') or hasAuthority('PERFORMANCE_EVALUATE')")
    public PerformanceService.ObjectiveView updateObjective(@PathVariable Long reviewId,@PathVariable Long objectiveId,@Valid @RequestBody PerformanceService.ObjectiveRequest request) { return performance.updateObjective(reviewId,objectiveId,request); }

    @PostMapping("/reviews/{reviewId}/evidence")
    @PreAuthorize("hasAuthority('PERFORMANCE_SELF_ASSESS') or hasAuthority('PERFORMANCE_EVALUATE')")
    public PerformanceService.EvidenceView addEvidence(@PathVariable Long reviewId,@Valid @RequestBody PerformanceService.EvidenceRequest request) { return performance.addEvidence(reviewId,request); }

    @GetMapping("/reviews/{reviewId}/history")
    @PreAuthorize("hasAuthority('PERFORMANCE_VIEW')")
    public List<PerformanceService.HistoryView> history(@PathVariable Long reviewId) { return performance.reviewHistory(reviewId); }
}
