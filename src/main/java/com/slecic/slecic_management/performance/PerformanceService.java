package com.slecic.slecic_management.performance;

import com.slecic.slecic_management.common.exception.Conflict;
import com.slecic.slecic_management.common.exception.InvalidOperation;
import com.slecic.slecic_management.common.exception.MissingResource;
import com.slecic.slecic_management.department.DepartmentRepository;
import com.slecic.slecic_management.document.DocumentAccessService;
import com.slecic.slecic_management.document.DocumentRepository;
import com.slecic.slecic_management.employee.EmployeeRepository;
import com.slecic.slecic_management.membership.MembershipRepository;
import com.slecic.slecic_management.project.ProjectRepository;
import com.slecic.slecic_management.security.account.UserAccountRepository;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import com.slecic.slecic_management.task.Task;
import com.slecic.slecic_management.task.TaskRepository;
import com.slecic.slecic_management.security.authorization.ProjectAccessService;
import com.slecic.slecic_management.security.authorization.TaskAccessService;
import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PerformanceService {
    public record PeriodRequest(@NotBlank @Size(max=150) String name, @NotNull LocalDate startsOn, @NotNull LocalDate endsOn) {}
    public record CriterionRequest(@NotBlank @Size(max=50) String code, @NotBlank @Size(max=150) String name,
        @Size(max=1000) String description, @NotNull @DecimalMin("0.01") @DecimalMax("100.00") BigDecimal weightPercent, int sortOrder) {}
    public record CreateReviewRequest(@NotNull Long periodId, @NotNull Long employeeId, @NotNull Long departmentId) {}
    public record CriterionScoreRequest(@NotNull Long criterionId, @NotNull @Min(1) @Max(5) Integer score, @Size(max=1000) String comment) {}
    public record EvaluationRequest(@NotBlank @Size(max=2000) String summary, @Size(max=2000) String strengths,
        @Size(max=2000) String improvementAreas, @Size(max=2000) String developmentRecommendations,
        @NotEmpty List<@NotNull CriterionScoreRequest> scores) {}
    public record ObjectiveRequest(@NotBlank @Size(max=200) String name, @Size(max=2000) String description,
        @NotBlank @Size(max=150) String measure, @NotNull @DecimalMin(value="0.0001") BigDecimal targetValue,
        @NotNull @DecimalMin(value="0.0000") BigDecimal currentValue, @NotBlank @Size(max=50) String unit) {}
    public record EvidenceRequest(@NotNull PerformanceEvidenceType type, Long taskId, Long projectId, Long documentId,
        @NotBlank @Size(max=2000) String contribution, @Size(max=1000) String complexityContext,
        @Size(max=1000) String responsibilityContext, @Size(max=1000) String outcomeContext,
        @Size(max=1000) String deliveryContext) {}

    public record CriterionView(Long id, String code, String name, String description, BigDecimal weightPercent, int sortOrder) {}
    public record PeriodView(Long id, String name, LocalDate startsOn, LocalDate endsOn, ReviewPeriodStatus status, List<CriterionView> criteria) {}
    public record ScoreView(Long criterionId, String criterionCode, String criterionName, int score, BigDecimal weightPercent,
        BigDecimal weightedContribution, String comment) {}
    public record EvaluationView(Long id, EvaluationType type, Long evaluatorAccountId, BigDecimal overallScore,
        String summary, String strengths, String improvementAreas, String developmentRecommendations,
        LocalDateTime submittedAt, List<ScoreView> scores) {}
    public record ObjectiveView(Long id, String name, String description, String measure, BigDecimal targetValue,
        BigDecimal currentValue, String unit, BigDecimal progressPercent, ObjectiveStatus status) {}
    public record EvidenceView(Long id, PerformanceEvidenceType type, Long taskId, Long projectId, Long documentId, String contribution,
        String complexityContext, String responsibilityContext, String outcomeContext, String deliveryContext,
        Long recordedByAccountId, LocalDateTime createdAt) {}
    public record HistoryView(Long id, PerformanceReviewStatus fromStatus, PerformanceReviewStatus toStatus,
        Long actorAccountId, String details, LocalDateTime occurredAt) {}
    public record ReviewView(Long id, Long periodId, String periodName, Long employeeId, String employeeNumber,
        String employeeName, Long departmentId, PerformanceReviewStatus status, List<EvaluationView> evaluations,
        List<ObjectiveView> objectives, List<EvidenceView> evidence, List<HistoryView> history) {}

    private final ReviewPeriodRepository periods;
    private final PerformanceCriterionRepository criteria;
    private final PerformanceReviewRepository reviews;
    private final PerformanceEvaluationRepository evaluations;
    private final PerformanceEvaluationScoreRepository scores;
    private final PerformanceObjectiveRepository objectives;
    private final PerformanceEvidenceRepository evidence;
    private final PerformanceReviewHistoryRepository history;
    private final PerformanceScoreCalculator scoreCalculator;
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final MembershipRepository memberships;
    private final UserAccountRepository accounts;
    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final DocumentRepository documents;
    private final PerformanceAccessService access;
    private final ProjectAccessService projectAccess;
    private final TaskAccessService taskAccess;
    private final DocumentAccessService documentAccess;
    private final SecurityAuditService audit;

    public PerformanceService(ReviewPeriodRepository periods, PerformanceCriterionRepository criteria,
        PerformanceReviewRepository reviews, PerformanceEvaluationRepository evaluations,
        PerformanceEvaluationScoreRepository scores, PerformanceObjectiveRepository objectives,
        PerformanceEvidenceRepository evidence, PerformanceReviewHistoryRepository history, PerformanceScoreCalculator scoreCalculator,
        EmployeeRepository employees, DepartmentRepository departments, MembershipRepository memberships,
        UserAccountRepository accounts, ProjectRepository projects, TaskRepository tasks, DocumentRepository documents,
        PerformanceAccessService access, ProjectAccessService projectAccess, TaskAccessService taskAccess, DocumentAccessService documentAccess,
        SecurityAuditService audit) {
        this.periods=periods; this.criteria=criteria; this.reviews=reviews; this.evaluations=evaluations;
        this.scores=scores; this.objectives=objectives; this.evidence=evidence; this.history=history;
        this.scoreCalculator=scoreCalculator;
        this.employees=employees; this.departments=departments; this.memberships=memberships; this.accounts=accounts;
        this.projects=projects; this.tasks=tasks; this.documents=documents; this.access=access; this.projectAccess=projectAccess;
        this.taskAccess=taskAccess; this.documentAccess=documentAccess; this.audit=audit;
    }

    @Transactional(readOnly=true)
    public List<PeriodView> periods() {
        access.requirePermission("PERFORMANCE_VIEW");
        return periods.findAll(Sort.by(Sort.Direction.DESC,"startsOn")).stream().map(this::periodView).toList();
    }

    @Transactional
    public PeriodView createPeriod(PeriodRequest request) {
        access.assertCanManagePeriods(); validatePeriod(request);
        if (periods.existsByNameIgnoreCase(request.name().trim())) throw new Conflict("Review period name already exists");
        ReviewPeriod period = new ReviewPeriod(); period.name=request.name().trim(); period.startsOn=request.startsOn(); period.endsOn=request.endsOn();
        period.createdBy=accounts.getReferenceById(access.principal().accountId()); periods.saveAndFlush(period);
        audit("PERFORMANCE_PERIOD_CREATED", null, "periodId="+period.id+";status=DRAFT");
        return periodView(period);
    }

    @Transactional
    public PeriodView updatePeriod(Long id, PeriodRequest request) {
        access.assertCanManagePeriods(); ReviewPeriod period=requirePeriod(id); validatePeriod(request);
        if (period.status!=ReviewPeriodStatus.DRAFT) throw new InvalidOperation("Only a draft review period can be edited");
        if (periods.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) throw new Conflict("Review period name already exists");
        period.name=request.name().trim(); period.startsOn=request.startsOn(); period.endsOn=request.endsOn();
        audit("PERFORMANCE_PERIOD_UPDATED", null, "periodId="+id+";fields=name,dates"); return periodView(period);
    }

    @Transactional
    public CriterionView addCriterion(Long periodId, CriterionRequest request) {
        access.assertCanManagePeriods(); ReviewPeriod period=requirePeriod(periodId); requireDraft(period);
        validateCriterion(request);
        String code=request.code().trim().toUpperCase(Locale.ROOT);
        if (criteria.existsByPeriodIdAndCodeIgnoreCase(periodId, code)) throw new Conflict("Criterion code already exists");
        PerformanceCriterion criterion=new PerformanceCriterion(); criterion.period=period; criterion.code=code;
        criterion.name=request.name().trim(); criterion.description=trim(request.description()); criterion.weightPercent=request.weightPercent(); criterion.sortOrder=request.sortOrder();
        criteria.saveAndFlush(criterion); audit("PERFORMANCE_CRITERION_CREATED", null, "periodId="+periodId+";criterionId="+criterion.id);
        return criterionView(criterion);
    }

    @Transactional
    public CriterionView updateCriterion(Long periodId, Long criterionId, CriterionRequest request) {
        access.assertCanManagePeriods(); ReviewPeriod period=requirePeriod(periodId); requireDraft(period); validateCriterion(request);
        PerformanceCriterion criterion=criteria.findById(criterionId).orElseThrow(()->new MissingResource("Performance criterion not found"));
        if (!criterion.period.id.equals(periodId)) throw new MissingResource("Performance criterion not found");
        String code=request.code().trim().toUpperCase(Locale.ROOT);
        if (!code.equalsIgnoreCase(criterion.code) && criteria.existsByPeriodIdAndCodeIgnoreCase(periodId, code)) throw new Conflict("Criterion code already exists");
        criterion.code=code; criterion.name=request.name().trim(); criterion.description=trim(request.description()); criterion.weightPercent=request.weightPercent(); criterion.sortOrder=request.sortOrder();
        audit("PERFORMANCE_CRITERION_UPDATED", null, "periodId="+periodId+";criterionId="+criterionId); return criterionView(criterion);
    }

    @Transactional
    public void deleteCriterion(Long periodId, Long criterionId) {
        access.assertCanManagePeriods(); ReviewPeriod period=requirePeriod(periodId); requireDraft(period);
        PerformanceCriterion criterion=criteria.findById(criterionId).orElseThrow(()->new MissingResource("Performance criterion not found"));
        if (!criterion.period.id.equals(periodId)) throw new MissingResource("Performance criterion not found");
        criteria.delete(criterion); audit("PERFORMANCE_CRITERION_REMOVED", null, "periodId="+periodId+";criterionId="+criterionId);
    }

    @Transactional
    public PeriodView openPeriod(Long id) {
        access.assertCanManagePeriods(); ReviewPeriod period=requirePeriod(id); requireDraft(period);
        List<PerformanceCriterion> periodCriteria=criteria.findByPeriodIdOrderBySortOrderAscIdAsc(id);
        BigDecimal total=periodCriteria.stream().map(c->c.weightPercent).reduce(BigDecimal.ZERO,BigDecimal::add);
        if (periodCriteria.isEmpty() || total.compareTo(new BigDecimal("100.00"))!=0) throw new InvalidOperation("Active criterion weights must total exactly 100 percent before opening");
        period.status=ReviewPeriodStatus.OPEN; audit("PERFORMANCE_PERIOD_STATUS_CHANGED",null,"periodId="+id+";from=DRAFT;to=OPEN");
        return periodView(period);
    }

    @Transactional
    public PeriodView closePeriod(Long id) {
        access.assertCanManagePeriods(); ReviewPeriod period=requirePeriod(id);
        if (period.status!=ReviewPeriodStatus.OPEN) throw new InvalidOperation("Only an open period can be closed");
        if (reviews.countByPeriodIdAndStatusNot(id,PerformanceReviewStatus.APPROVED)>0) throw new InvalidOperation("All reviews must be approved before closing the period");
        period.status=ReviewPeriodStatus.CLOSED; audit("PERFORMANCE_PERIOD_STATUS_CHANGED",null,"periodId="+id+";from=OPEN;to=CLOSED");
        return periodView(period);
    }

    @Transactional
    public ReviewView createReview(CreateReviewRequest request) {
        ReviewPeriod period=requirePeriod(request.periodId());
        if (period.status!=ReviewPeriodStatus.OPEN) throw new InvalidOperation("Reviews can only be created in an open period");
        var department=departments.findById(request.departmentId()).orElseThrow(()->new MissingResource("Department not found"));
        access.assertCanCreateReview(department.id);
        var employee=employees.findById(request.employeeId()).orElseThrow(()->new MissingResource("Employee not found"));
        boolean membership=memberships.findByEmployeeIdAndEndDateIsNull(employee.id).stream().anyMatch(m->m.department.id.equals(department.id));
        if (!membership) throw new InvalidOperation("Review department must be a current employee department");
        if (reviews.existsByPeriodIdAndEmployeeId(period.id,employee.id)) throw new Conflict("A review already exists for this employee and period");
        PerformanceReview review=new PerformanceReview(); review.period=period; review.employee=employee; review.department=department;
        review.createdBy=accounts.getReferenceById(access.principal().accountId()); reviews.saveAndFlush(review);
        transition(review,null,PerformanceReviewStatus.DRAFT,"created"); audit("PERFORMANCE_REVIEW_CREATED",review,"departmentId="+department.id);
        return reviewView(review,true);
    }

    @Transactional(readOnly=true)
    public Page<ReviewView> listReviews(Long periodId, PerformanceReviewStatus status, Long departmentId, String search, int page, int size) {
        if (page<0 || size<1 || size>100) throw new InvalidOperation("Invalid page or size");
        var p=access.principal(); access.requirePermission("PERFORMANCE_VIEW");
        Specification<PerformanceReview> spec=(root,query,cb)->{
            var filters=new ArrayList<jakarta.persistence.criteria.Predicate>();
            if (periodId!=null) filters.add(cb.equal(root.get("period").get("id"),periodId));
            if (status!=null) filters.add(cb.equal(root.get("status"),status));
            if (p.isOrganizationWide()) { }
            else if (p.roleCodes().contains("DEPARTMENT_HEAD")) filters.add(root.get("department").get("id").in(p.departmentIds()));
            else if (p.employeeId()!=null) filters.add(cb.equal(root.get("employee").get("id"),p.employeeId()));
            else return cb.disjunction();
            if (departmentId!=null) {
                if (!p.isOrganizationWide() && p.roleCodes().contains("DEPARTMENT_HEAD") && !p.departmentIds().contains(departmentId)) return cb.disjunction();
                filters.add(cb.equal(root.get("department").get("id"),departmentId));
            }
            if (search!=null && !search.isBlank()) {
                String pattern="%"+search.trim().toLowerCase(Locale.ROOT).replace("%","\\%").replace("_","\\_")+"%";
                filters.add(cb.or(cb.like(cb.lower(root.get("employee").get("employeeNumber")),pattern,'\\'),
                    cb.like(cb.lower(root.get("employee").get("firstName")),pattern,'\\'),cb.like(cb.lower(root.get("employee").get("lastName")),pattern,'\\')));
            }
            return cb.and(filters.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        return reviews.findAll(spec,PageRequest.of(page,size,Sort.by(Sort.Direction.DESC,"createdAt"))).map(r->reviewView(r,false));
    }

    @Transactional(readOnly=true)
    public ReviewView getReview(Long id) { PerformanceReview review=requireReview(id); access.assertCanView(review); return reviewView(review,true); }

    @Transactional
    public EvaluationView submitSelfAssessment(Long reviewId, EvaluationRequest request) {
        PerformanceReview review=requireReview(reviewId); access.assertCanSelfAssess(review);
        if (review.status!=PerformanceReviewStatus.DRAFT || review.period.status!=ReviewPeriodStatus.OPEN) throw new InvalidOperation("Self-assessment is not open");
        PerformanceEvaluation evaluation=saveEvaluation(review,EvaluationType.SELF,request);
        transition(review,PerformanceReviewStatus.DRAFT,PerformanceReviewStatus.SELF_SUBMITTED,"selfAssessmentId="+evaluation.id);
        audit("PERFORMANCE_SELF_ASSESSMENT_SUBMITTED",review,"evaluationId="+evaluation.id+";score="+evaluation.overallScore);
        return evaluationView(evaluation);
    }

    @Transactional
    public EvaluationView evaluate(Long reviewId, EvaluationRequest request) {
        PerformanceReview review=requireReview(reviewId); access.assertCanEvaluate(review);
        if (Objects.equals(access.principal().employeeId(),review.employee.getId())) throw new InvalidOperation("A reviewer cannot evaluate their own review");
        if (review.status!=PerformanceReviewStatus.SELF_SUBMITTED || review.period.status!=ReviewPeriodStatus.OPEN) throw new InvalidOperation("Employee self-assessment must be submitted before manager evaluation");
        PerformanceEvaluation evaluation=saveEvaluation(review,EvaluationType.MANAGER,request);
        transition(review,PerformanceReviewStatus.SELF_SUBMITTED,PerformanceReviewStatus.EVALUATED,"managerEvaluationId="+evaluation.id);
        audit("PERFORMANCE_EVALUATION_SUBMITTED",review,"evaluationId="+evaluation.id+";score="+evaluation.overallScore);
        return evaluationView(evaluation);
    }

    @Transactional
    public ReviewView approve(Long reviewId) {
        PerformanceReview review=requireReview(reviewId); access.assertCanApprove(review);
        if (review.status!=PerformanceReviewStatus.EVALUATED || review.period.status!=ReviewPeriodStatus.OPEN) throw new InvalidOperation("Only an evaluated review in an open period can be approved");
        transition(review,PerformanceReviewStatus.EVALUATED,PerformanceReviewStatus.APPROVED,"approved");
        audit("PERFORMANCE_REVIEW_APPROVED",review,"status=APPROVED"); return reviewView(review,true);
    }

    @Transactional
    public ObjectiveView addObjective(Long reviewId, ObjectiveRequest request) {
        PerformanceReview review=requireReview(reviewId); assertCanEditContent(review); validateObjective(request);
        PerformanceObjective objective=new PerformanceObjective(); objective.review=review; fillObjective(objective,request);
        objective.createdBy=accounts.getReferenceById(access.principal().accountId()); objectives.saveAndFlush(objective);
        audit("PERFORMANCE_OBJECTIVE_CREATED",review,"objectiveId="+objective.id); return objectiveView(objective);
    }

    @Transactional
    public ObjectiveView updateObjective(Long reviewId, Long objectiveId, ObjectiveRequest request) {
        PerformanceReview review=requireReview(reviewId); assertCanEditContent(review); validateObjective(request);
        PerformanceObjective objective=objectives.findById(objectiveId).orElseThrow(()->new MissingResource("Performance objective not found"));
        if (!objective.review.id.equals(reviewId)) throw new MissingResource("Performance objective not found");
        fillObjective(objective,request); audit("PERFORMANCE_OBJECTIVE_UPDATED",review,"objectiveId="+objectiveId+";progress="+objective.progressPercent);
        return objectiveView(objective);
    }

    @Transactional
    public EvidenceView addEvidence(Long reviewId, EvidenceRequest request) {
        PerformanceReview review=requireReview(reviewId); assertCanEditContent(review); validateEvidence(request);
        PerformanceEvidence item=new PerformanceEvidence(); item.review=review; item.type=request.type(); item.contribution=request.contribution().trim();
        item.complexityContext=trim(request.complexityContext()); item.responsibilityContext=trim(request.responsibilityContext());
        item.outcomeContext=trim(request.outcomeContext()); item.deliveryContext=trim(request.deliveryContext());
        if (request.type()==PerformanceEvidenceType.TASK) {
            Task task=tasks.findDetailedById(request.taskId()).orElseThrow(()->new MissingResource("Task not found"));
            if (task.assigneeLinks.stream().noneMatch(a->Objects.equals(a.employee.getId(),review.employee.getId())) &&
                (task.taskLead==null || !Objects.equals(task.taskLead.getId(),review.employee.getId()))) throw new InvalidOperation("Evidence task must be assigned to the reviewed employee or list them as task lead");
            if (!access.principal().isOrganizationWide()) taskAccess.assertCanView(task);
            item.task=task;
        } else if (request.type()==PerformanceEvidenceType.PROJECT) {
            var project=projects.findDetailedById(request.projectId()).orElseThrow(()->new MissingResource("Project not found"));
            projectAccess.assertCanView(project); item.project=project;
        } else if (request.type()==PerformanceEvidenceType.DOCUMENT) {
            var document=documents.findById(request.documentId()).orElseThrow(()->new MissingResource("Document not found"));
            documentAccess.assertCanView(document); item.document=document;
        }
        item.recordedBy=accounts.getReferenceById(access.principal().accountId()); evidence.saveAndFlush(item);
        audit("PERFORMANCE_EVIDENCE_ADDED",review,"evidenceId="+item.id+";type="+item.type); return evidenceView(item);
    }

    @Transactional(readOnly=true)
    public List<HistoryView> reviewHistory(Long reviewId) {
        PerformanceReview review=requireReview(reviewId); access.assertCanView(review);
        return history.findByReviewIdOrderByOccurredAtAscIdAsc(reviewId).stream().map(h->new HistoryView(h.id,h.fromStatus,h.toStatus,h.actor.getId(),h.details,h.occurredAt)).toList();
    }

    private PerformanceEvaluation saveEvaluation(PerformanceReview review, EvaluationType type, EvaluationRequest request) {
        if (request==null || request.scores()==null) throw new InvalidOperation("Evaluation criteria scores are required");
        List<PerformanceCriterion> periodCriteria=criteria.findByPeriodIdOrderBySortOrderAscIdAsc(review.period.id);
        PerformanceScoreCalculator.Result calculated=scoreCalculator.calculate(periodCriteria,request.scores().stream()
            .map(s->s==null?null:new PerformanceScoreCalculator.ScoreInput(s.criterionId(),s.score(),s.comment())).toList());
        PerformanceEvaluation evaluation=new PerformanceEvaluation(); evaluation.review=review; evaluation.type=type;
        evaluation.evaluator=accounts.getReferenceById(access.principal().accountId()); evaluation.summary=request.summary().trim();
        evaluation.strengths=trim(request.strengths()); evaluation.improvementAreas=trim(request.improvementAreas());
        evaluation.developmentRecommendations=trim(request.developmentRecommendations()); evaluation.overallScore=calculated.overallScore();
        evaluations.saveAndFlush(evaluation);
        for (PerformanceScoreCalculator.ScoredCriterion input:calculated.scores()) {
            PerformanceEvaluationScore score=new PerformanceEvaluationScore(); score.evaluation=evaluation; score.criterion=input.criterion();
            score.score=input.score(); score.weightSnapshot=input.weight(); score.weightedContribution=input.weightedContribution(); score.comment=trim(input.comment()); scores.save(score);
        }
        return evaluation;
    }

    private void assertCanEditContent(PerformanceReview review) {
        if (review.period.status!=ReviewPeriodStatus.OPEN) throw new InvalidOperation("Review period is not open");
        if (Objects.equals(access.principal().employeeId(),review.employee.getId())) {
            access.assertCanSelfAssess(review);
            if (review.status!=PerformanceReviewStatus.DRAFT) throw new InvalidOperation("Employee evidence and objectives are locked after self-assessment submission");
            return;
        }
        access.assertCanEvaluate(review);
        if (review.status==PerformanceReviewStatus.EVALUATED || review.status==PerformanceReviewStatus.APPROVED) throw new InvalidOperation("Evaluated review content is historical and read-only");
    }

    private void validateEvidence(EvidenceRequest request) {
        if (request==null || request.type()==null || request.contribution()==null || request.contribution().isBlank()) throw new InvalidOperation("Evidence type and contribution are required");
        if (request.type()==PerformanceEvidenceType.TASK && (request.taskId()==null || request.projectId()!=null)) throw new InvalidOperation("Task evidence requires only a task ID");
        if (request.type()==PerformanceEvidenceType.PROJECT && (request.projectId()==null || request.taskId()!=null || request.documentId()!=null)) throw new InvalidOperation("Project evidence requires only a project ID");
        if (request.type()==PerformanceEvidenceType.DOCUMENT && (request.documentId()==null || request.taskId()!=null || request.projectId()!=null)) throw new InvalidOperation("Document evidence requires only a document ID");
        if (request.type()==PerformanceEvidenceType.TASK && request.documentId()!=null) throw new InvalidOperation("Task evidence cannot contain a document ID");
        if (request.type()==PerformanceEvidenceType.OTHER && (request.taskId()!=null || request.projectId()!=null || request.documentId()!=null)) throw new InvalidOperation("Other evidence cannot contain a task, project or document ID");
    }
    private void validateObjective(ObjectiveRequest request) {
        if (request==null || request.targetValue()==null || request.currentValue()==null || request.targetValue().signum()<=0 || request.currentValue().signum()<0) throw new InvalidOperation("Objective target must be positive and progress cannot be negative");
    }
    private void fillObjective(PerformanceObjective o,ObjectiveRequest r) {
        o.name=r.name().trim(); o.description=trim(r.description()); o.measure=r.measure().trim(); o.targetValue=r.targetValue();
        o.currentValue=r.currentValue(); o.unit=r.unit().trim(); o.progressPercent=r.currentValue().multiply(new BigDecimal("100")).divide(r.targetValue(),2,RoundingMode.HALF_UP).min(new BigDecimal("100.00"));
        o.status=o.progressPercent.compareTo(new BigDecimal("100.00"))>=0?ObjectiveStatus.ACHIEVED:ObjectiveStatus.OPEN;
    }
    private void transition(PerformanceReview review,PerformanceReviewStatus from,PerformanceReviewStatus to,String details) {
        review.status=to; PerformanceReviewHistory item=new PerformanceReviewHistory(); item.review=review; item.fromStatus=from; item.toStatus=to;
        item.actor=accounts.getReferenceById(access.principal().accountId()); item.details=details; history.save(item);
        audit("PERFORMANCE_REVIEW_STATUS_CHANGED",review,"from="+(from==null?"NONE":from)+";to="+to+";"+details);
    }
    private void audit(String event,PerformanceReview review,String details) {
        String message=(review==null?"":"reviewId="+review.id+";employeeId="+review.employee.id+";")+details;
        audit.record(event,access.principal().accountId(),null,review==null?null:review.employee.getId(),message);
    }
    private PeriodView periodView(ReviewPeriod p) { return new PeriodView(p.id,p.name,p.startsOn,p.endsOn,p.status,criteria.findByPeriodIdOrderBySortOrderAscIdAsc(p.id).stream().map(this::criterionView).toList()); }
    private CriterionView criterionView(PerformanceCriterion c) { return new CriterionView(c.id,c.code,c.name,c.description,c.weightPercent,c.sortOrder); }
    private ReviewView reviewView(PerformanceReview r,boolean detailed) {
        List<EvaluationView> eval=detailed?evaluations.findByReviewIdOrderBySubmittedAtAscIdAsc(r.id).stream().map(this::evaluationView).toList():List.of();
        List<ObjectiveView> objs=detailed?objectives.findByReviewIdOrderByIdAsc(r.id).stream().map(this::objectiveView).toList():List.of();
        List<EvidenceView> evid=detailed?evidence.findByReviewIdOrderByCreatedAtAscIdAsc(r.id).stream().map(this::evidenceView).toList():List.of();
        List<HistoryView> hist=detailed?history.findByReviewIdOrderByOccurredAtAscIdAsc(r.id).stream().map(h->new HistoryView(h.id,h.fromStatus,h.toStatus,h.actor.getId(),h.details,h.occurredAt)).toList():List.of();
        return new ReviewView(r.id,r.period.id,r.period.name,r.employee.id,r.employee.employeeNumber,r.employee.firstName+" "+r.employee.lastName,r.department.id,r.status,eval,objs,evid,hist);
    }
    private EvaluationView evaluationView(PerformanceEvaluation e) {
        List<ScoreView> scoreViews=scores.findByEvaluationIdOrderByCriterionSortOrderAscCriterionIdAsc(e.id).stream().map(s->new ScoreView(s.criterion.id,s.criterion.code,s.criterion.name,s.score,s.weightSnapshot,s.weightedContribution,s.comment)).toList();
        return new EvaluationView(e.id,e.type,e.evaluator.getId(),e.overallScore,e.summary,e.strengths,e.improvementAreas,e.developmentRecommendations,e.submittedAt,scoreViews);
    }
    private ObjectiveView objectiveView(PerformanceObjective o) { return new ObjectiveView(o.id,o.name,o.description,o.measure,o.targetValue,o.currentValue,o.unit,o.progressPercent,o.status); }
    private EvidenceView evidenceView(PerformanceEvidence e) { return new EvidenceView(e.id,e.type,e.task==null?null:e.task.getId(),e.project==null?null:e.project.getId(),e.document==null?null:e.document.getId(),e.contribution,e.complexityContext,e.responsibilityContext,e.outcomeContext,e.deliveryContext,e.recordedBy.getId(),e.createdAt); }
    private ReviewPeriod requirePeriod(Long id) { return periods.findById(id).orElseThrow(()->new MissingResource("Review period not found")); }
    private PerformanceReview requireReview(Long id) { return reviews.findDetailedById(id).orElseThrow(()->new MissingResource("Performance review not found")); }
    private void requireDraft(ReviewPeriod p) { if(p.status!=ReviewPeriodStatus.DRAFT)throw new InvalidOperation("Review period configuration is locked after opening"); }
    private void validatePeriod(PeriodRequest r) { if(r==null||r.name()==null||r.name().isBlank()||r.startsOn()==null||r.endsOn()==null||r.endsOn().isBefore(r.startsOn()))throw new InvalidOperation("Review period requires a name and valid date range"); }
    private void validateCriterion(CriterionRequest r) { if(r==null||r.code()==null||r.code().isBlank()||r.name()==null||r.name().isBlank()||r.weightPercent()==null||r.weightPercent().compareTo(BigDecimal.ZERO)<=0||r.weightPercent().compareTo(new BigDecimal("100"))>0)throw new InvalidOperation("Criterion requires a code, name and weight between 0 and 100"); }
    private String trim(String value) { return value==null||value.isBlank()?null:value.trim(); }
}
