package com.slecic.slecic_management.task;

import com.slecic.slecic_management.common.exception.Conflict;
import com.slecic.slecic_management.common.exception.InvalidOperation;
import com.slecic.slecic_management.common.exception.MissingResource;
import com.slecic.slecic_management.department.Department;
import com.slecic.slecic_management.department.DepartmentRepository;
import com.slecic.slecic_management.employee.Employee;
import com.slecic.slecic_management.employee.EmployeeRepository;
import com.slecic.slecic_management.employee.EmploymentStatus;
import com.slecic.slecic_management.project.Project;
import com.slecic.slecic_management.project.ProjectRepository;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import com.slecic.slecic_management.security.auth.CurrentUserService;
import com.slecic.slecic_management.security.authorization.TaskAccessService;
import com.slecic.slecic_management.security.authorization.ProjectAccessService;
import com.slecic.slecic_management.membership.MembershipRepository;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService {

    private final TaskRepository tasks;
    private final TaskStatusHistoryRepository history;
    private final DepartmentRepository departments;
    private final EmployeeRepository employees;
    private final ProjectRepository projects;
    private final MembershipRepository memberships;
    private final TaskAccessService access;
    private final ProjectAccessService projectAccess;
    private final CurrentUserService current;
    private final SecurityAuditService audit;

    public TaskService(TaskRepository tasks, TaskStatusHistoryRepository history,
        DepartmentRepository departments, EmployeeRepository employees, ProjectRepository projects,
        MembershipRepository memberships, TaskAccessService access, ProjectAccessService projectAccess, CurrentUserService current,
        SecurityAuditService audit) {
        this.tasks = tasks; this.history = history; this.departments = departments;
        this.employees = employees; this.projects = projects; this.memberships = memberships;
        this.access = access; this.projectAccess = projectAccess; this.current = current; this.audit = audit;
    }

    public record CreateRequest(@NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 200) String name, @Size(max = 4000) String description,
        Long projectId, @NotNull Long ownerDepartmentId,
        @NotNull Set<@NotNull Long> collaboratingDepartmentIds,
        @NotNull Set<@NotNull Long> assigneeEmployeeIds, Long taskLeadEmployeeId,
        LocalDate dueDate, @NotNull TaskPriority priority) {}

    public record UpdateRequest(@NotBlank @Size(max = 200) String name,
        @Size(max = 4000) String description, LocalDate dueDate, @NotNull TaskPriority priority) {}

    public record CollaborationRequest(@NotNull Set<@NotNull Long> departmentIds,
        @NotNull Set<@NotNull Long> assigneeEmployeeIds, Long taskLeadEmployeeId) {}

    public record View(Long id, String code, String name, String description, Long projectId,
        Long ownerDepartmentId, Set<Long> collaboratingDepartmentIds, Set<Long> assigneeEmployeeIds,
        Long taskLeadEmployeeId, LocalDate dueDate, TaskStatus status, TaskPriority priority,
        boolean active, Long approvedByEmployeeId, LocalDateTime approvedAt) {}

    public record HistoryView(TaskStatus fromStatus, TaskStatus toStatus, Long actorEmployeeId,
        String comment, LocalDateTime changedAt) {}

    @Transactional(readOnly = true)
    public Page<View> list(String search, TaskStatus status, TaskPriority priority,
        Long departmentId, Long projectId, int page, int size) {
        CurrentPrincipal principal = current.require();
        Set<Long> memberDepartments = access.currentDepartmentIds(principal.employeeId());
        Set<Long> roleDepartments = principal.departmentIds().stream().filter(id -> id != 0L)
            .collect(Collectors.toSet());
        Specification<Task> specification = (root, query, cb) -> {
            var predicate = cb.isTrue(root.get("active"));
            if (status != null) predicate = cb.and(predicate, cb.equal(root.get("status"), status));
            if (priority != null) predicate = cb.and(predicate, cb.equal(root.get("priority"), priority));
            if (projectId != null) predicate = cb.and(predicate, cb.equal(root.get("project").get("id"), projectId));
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.toLowerCase(Locale.ROOT) + "%";
                predicate = cb.and(predicate, cb.or(cb.like(cb.lower(root.get("code")), pattern),
                    cb.like(cb.lower(root.get("name")), pattern)));
            }
            Set<Long> scope = principal.roleCodes().contains("DEPARTMENT_HEAD") ? roleDepartments : memberDepartments;
            if (!principal.isOrganizationWide()) {
                var visible = taskDepartmentPredicate(root, query, cb, scope);
                if (!principal.roleCodes().contains("DEPARTMENT_HEAD") && principal.employeeId() != null) {
                    var assignees = query.subquery(Long.class);
                    var assignment = assignees.from(TaskAssignee.class);
                    var direct = cb.or(cb.equal(root.get("taskLead").get("id"), principal.employeeId()),
                        cb.exists(assignees.select(assignment.get("task").get("id"))
                            .where(cb.equal(assignment.get("task").get("id"), root.get("id")),
                                cb.equal(assignment.get("employee").get("id"), principal.employeeId()))));
                    visible = cb.or(visible, direct);
                }
                predicate = cb.and(predicate, visible);
            }
            if (departmentId != null) {
                if (!principal.isOrganizationWide() && !scope.contains(departmentId)) return cb.disjunction();
                predicate = cb.and(predicate, taskDepartmentPredicate(root, query, cb, Set.of(departmentId)));
            }
            return predicate;
        };
        return tasks.findAll(specification, PageRequest.of(page, size,
            Sort.by("dueDate").ascending().and(Sort.by("id")))).map(TaskService::view);
    }

    private static jakarta.persistence.criteria.Predicate taskDepartmentPredicate(
        jakarta.persistence.criteria.Root<Task> root,
        jakarta.persistence.criteria.CriteriaQuery<?> query,
        jakarta.persistence.criteria.CriteriaBuilder cb,
        Set<Long> departmentIds
    ) {
        if (departmentIds.isEmpty()) return cb.disjunction();
        var subquery = query.subquery(Long.class);
        var taskRoot = subquery.from(Task.class);
        var collaboration = taskRoot.join("collaboratingDepartments");
        subquery.select(taskRoot.get("id")).where(
            cb.equal(taskRoot.get("id"), root.get("id")),
            collaboration.get("id").in(departmentIds)
        );
        return cb.or(root.get("ownerDepartment").get("id").in(departmentIds), cb.exists(subquery));
    }

    @Transactional(readOnly = true)
    public View get(Long id) { Task task = requireTask(id); access.assertCanView(task); return view(task); }

    @Transactional
    public View create(CreateRequest request) {
        CurrentPrincipal actor = current.require();
        Department owner = requireDepartment(request.ownerDepartmentId());
        if (!actor.isOrganizationWide() && (!actor.roleCodes().contains("DEPARTMENT_HEAD") ||
            !actor.departmentIds().contains(owner.id))) throw new org.springframework.security.access.AccessDeniedException("Access denied");
        if (!actor.isOrganizationWide() && (!request.assigneeEmployeeIds().isEmpty() ||
            !request.collaboratingDepartmentIds().isEmpty()) &&
            !actor.permissionCodes().contains("TASK_ASSIGN")) {
            throw new org.springframework.security.access.AccessDeniedException("Task assignment permission required");
        }
        if (tasks.existsByCodeIgnoreCase(request.code().trim())) throw new Conflict("Task code already exists");
        Set<Department> collaborators = resolveDepartments(request.collaboratingDepartmentIds());
        Set<Long> taskDepts = new HashSet<>(); taskDepts.add(owner.id);
        collaborators.stream().map(d -> d.id).forEach(taskDepts::add);
        Project project = request.projectId() == null ? null : projects.findDetailedById(request.projectId())
            .orElseThrow(() -> new MissingResource("Project not found"));
        if (project != null) {
            projectAccess.assertCanView(project);
            if (!project.active) throw new InvalidOperation("Inactive project cannot receive tasks");
            if (!project.ownerDepartment.id.equals(owner.id) &&
                project.participatingDepartments.stream().noneMatch(d -> d.id.equals(owner.id))) {
                throw new InvalidOperation("Task owner department must participate in the project");
            }
            Set<Long> projectDepartments = new HashSet<>();
            projectDepartments.add(project.ownerDepartment.id);
            project.participatingDepartments.stream().map(d -> d.id).forEach(projectDepartments::add);
            if (!projectDepartments.containsAll(taskDepts)) throw new InvalidOperation(
                "Task owner and collaborator departments must participate in the project");
        }
        Set<Employee> assignees = resolveAssignees(request.assigneeEmployeeIds(), taskDepts);
        Employee lead = request.taskLeadEmployeeId() == null ? null : requireActiveEmployee(request.taskLeadEmployeeId());
        if (lead != null && assignees.stream().noneMatch(employee -> employee.id.equals(lead.id))) {
            throw new InvalidOperation("Task lead must also be an assignee");
        }
        Task task = new Task(); task.code = request.code().trim(); task.name = request.name().trim();
        task.description = request.description(); task.project = project; task.ownerDepartment = owner;
        task.collaboratingDepartments = collaborators; task.taskLead = lead; task.dueDate = request.dueDate();
        task.status = TaskStatus.TODO; task.priority = request.priority();
        task.createdBy = requireActiveEmployee(actor.employeeId());
        setAssignees(task, assignees, task.createdBy);
        Task saved = tasks.saveAndFlush(task);
        recordHistory(saved, null, TaskStatus.TODO, "Task created");
        recordAudit("TASK_CREATED", saved, "code=" + saved.code);
        return view(saved);
    }

    @Transactional
    public View update(Long id, UpdateRequest request) {
        Task task = requireTask(id); access.assertCanManage(task);
        requireActive(task);
        task.name = request.name().trim(); task.description = request.description();
        task.dueDate = request.dueDate(); task.priority = request.priority();
        tasks.save(task); recordAudit("TASK_UPDATED", task, "name=" + task.name + ";priority=" + task.priority);
        return view(task);
    }

    @Transactional
    public View collaboration(Long id, CollaborationRequest request) {
        Task task = requireTask(id); access.assertCanManage(task); requireActive(task);
        Set<Department> collaborators = resolveDepartments(request.departmentIds());
        if (task.project != null) {
            Set<Long> projectDepartments = new HashSet<>();
            projectDepartments.add(task.project.ownerDepartment.id);
            task.project.participatingDepartments.stream().map(d -> d.id).forEach(projectDepartments::add);
            if (collaborators.stream().map(d -> d.id).anyMatch(departmentId -> !projectDepartments.contains(departmentId))) {
                throw new InvalidOperation("Collaborating departments must participate in the linked project");
            }
        }
        if (collaborators.stream().anyMatch(d -> d.id.equals(task.ownerDepartment.id))) {
            throw new InvalidOperation("Owning department is implicit and must not be added as a collaborator");
        }
        Set<Long> effectiveDepartments = new HashSet<>(); effectiveDepartments.add(task.ownerDepartment.id);
        collaborators.stream().map(d -> d.id).forEach(effectiveDepartments::add);
        Set<Employee> assignees = resolveAssignees(request.assigneeEmployeeIds(), effectiveDepartments);
        Employee lead = request.taskLeadEmployeeId() == null ? null : requireActiveEmployee(request.taskLeadEmployeeId());
        if (lead != null && assignees.stream().noneMatch(employee -> employee.id.equals(lead.id))) throw new InvalidOperation("Task lead must also be an assignee");
        Set<Long> before = task.collaboratingDepartments.stream().map(d -> d.id).collect(Collectors.toSet());
        task.collaboratingDepartments = collaborators; task.taskLead = lead;
        setAssignees(task, assignees, requireActiveEmployee(current.require().employeeId()));
        tasks.save(task);
        collaborators.stream().map(d -> d.id).filter(d -> !before.contains(d)).forEach(d -> recordAudit("TASK_DEPARTMENT_ADDED", task, "departmentId=" + d));
        before.stream().filter(d -> collaborators.stream().noneMatch(dep -> dep.id.equals(d))).forEach(d -> recordAudit("TASK_DEPARTMENT_REMOVED", task, "departmentId=" + d));
        recordAudit("TASK_ASSIGNEES_UPDATED", task, "assigneeCount=" + assignees.size());
        return view(task);
    }

    @Transactional
    public View changeStatus(Long id, TaskStatus target, String comment) {
        Task task = requireTask(id);
        CurrentPrincipal principal = current.require();
        boolean manager = principal.isOrganizationWide() || principal.roleCodes().contains("DEPARTMENT_HEAD");
        if (manager) access.assertCanManage(task);
        else access.assertCanSubmit(task);
        requireActive(task);
        if (target == TaskStatus.COMPLETED || target == TaskStatus.IN_REVIEW || target == TaskStatus.REJECTED) {
            throw new InvalidOperation("Use submit, reject, or approve task endpoints for review transitions");
        }
        if (!manager && target != TaskStatus.IN_PROGRESS && target != TaskStatus.BLOCKED) {
            throw new org.springframework.security.access.AccessDeniedException("Access denied");
        }
        if (!validTransition(task.status, target)) throw new InvalidOperation("Task status transition is not allowed");
        transition(task, target, comment);
        return view(task);
    }

    @Transactional
    public View submitForReview(Long id, String comment) {
        Task task = requireTask(id); access.assertCanView(task); access.assertCanSubmit(task); requireActive(task);
        if (task.status != TaskStatus.IN_PROGRESS && task.status != TaskStatus.REJECTED) throw new InvalidOperation("Only in-progress or rejected tasks can be submitted for review");
        transition(task, TaskStatus.IN_REVIEW, comment);
        return view(task);
    }

    @Transactional
    public View approve(Long id, String comment) {
        Task task = requireTask(id); access.assertCanApprove(task); requireActive(task);
        if (task.status != TaskStatus.IN_REVIEW) throw new InvalidOperation("Only tasks in review can be approved");
        task.status = TaskStatus.COMPLETED; task.approvedBy = requireActiveEmployee(current.require().employeeId());
        task.approvedAt = LocalDateTime.now(); tasks.save(task);
        recordHistory(task, TaskStatus.IN_REVIEW, TaskStatus.COMPLETED, comment);
        recordAudit("TASK_APPROVED", task, "approvedByEmployeeId=" + task.approvedBy.id);
        return view(task);
    }

    @Transactional
    public View reject(Long id, String comment) {
        Task task = requireTask(id); access.assertCanApprove(task); requireActive(task);
        if (task.status != TaskStatus.IN_REVIEW) throw new InvalidOperation("Only tasks in review can be rejected");
        transition(task, TaskStatus.REJECTED, comment);
        return view(task);
    }

    @Transactional
    public View deactivate(Long id) {
        Task task = requireTask(id); access.assertCanManage(task);
        if (task.active) { task.active = false; tasks.save(task); recordAudit("TASK_DEACTIVATED", task, "status=" + task.status); }
        return view(task);
    }

    @Transactional(readOnly = true)
    public List<HistoryView> history(Long id) {
        Task task = requireTask(id); access.assertCanView(task);
        return history.findByTaskIdOrderByChangedAtAscIdAsc(id).stream()
            .map(entry -> new HistoryView(entry.fromStatus, entry.toStatus, entry.actor.getId(), entry.comment, entry.changedAt)).toList();
    }

    private void transition(Task task, TaskStatus target, String comment) {
        TaskStatus from = task.status; task.status = target; task.approvedBy = null; task.approvedAt = null;
        tasks.save(task); recordHistory(task, from, target, comment);
        recordAudit("TASK_STATUS_CHANGED", task, "from=" + from + ";to=" + target);
    }

    private void recordHistory(Task task, TaskStatus from, TaskStatus to, String comment) {
        TaskStatusHistory entry = new TaskStatusHistory(); entry.task = task; entry.fromStatus = from;
        entry.toStatus = to; entry.actor = requireActiveEmployee(current.require().employeeId());
        entry.comment = comment; history.save(entry);
    }

    private void recordAudit(String event, Task task, String details) {
        audit.record(event, current.require().accountId(), null, null, "taskId=" + task.id + ";" + details);
    }

    private Task requireTask(Long id) {
        return tasks.findDetailedById(id).orElseThrow(() -> new MissingResource("Task not found"));
    }

    private Department requireDepartment(Long id) {
        Department department = departments.findById(id).orElseThrow(() -> new MissingResource("Department not found"));
        if (!department.active) throw new InvalidOperation("Inactive department cannot own or collaborate on a task");
        return department;
    }

    private Set<Department> resolveDepartments(Set<Long> ids) {
        Set<Department> result = new LinkedHashSet<>(); for (Long id : ids) result.add(requireDepartment(id)); return result;
    }

    private Employee requireActiveEmployee(Long id) {
        Employee employee = employees.findById(id).orElseThrow(() -> new MissingResource("Employee not found"));
        if (employee.employmentStatus != EmploymentStatus.ACTIVE) throw new InvalidOperation("Only active employees may participate in tasks");
        return employee;
    }

    private Set<Employee> resolveAssignees(Set<Long> ids, Set<Long> departmentsAllowed) {
        Set<Employee> result = new LinkedHashSet<>();
        for (Long id : ids) {
            Employee employee = requireActiveEmployee(id);
            Set<Long> currentDepartments = memberships.findByEmployeeIdAndEndDateIsNull(id).stream()
                .map(membership -> membership.department.id).collect(Collectors.toSet());
            if (currentDepartments.stream().noneMatch(departmentsAllowed::contains)) throw new InvalidOperation("Assignee must belong to the owning or a collaborating department");
            result.add(employee);
        }
        return result;
    }

    private void setAssignees(Task task, Set<Employee> employees, Employee assignedBy) {
        task.assigneeLinks.clear();
        for (Employee employee : employees) {
            TaskAssignee assignee = new TaskAssignee(); assignee.task = task; assignee.employee = employee;
            assignee.assignedBy = assignedBy; task.assigneeLinks.add(assignee);
        }
    }

    private static boolean validTransition(TaskStatus from, TaskStatus to) {
        if (from == to) return true;
        return switch (from) {
            case TODO -> to == TaskStatus.IN_PROGRESS || to == TaskStatus.CANCELLED;
            case IN_PROGRESS -> to == TaskStatus.BLOCKED || to == TaskStatus.CANCELLED;
            case BLOCKED -> to == TaskStatus.IN_PROGRESS || to == TaskStatus.CANCELLED;
            case REJECTED -> to == TaskStatus.IN_PROGRESS || to == TaskStatus.CANCELLED;
            case IN_REVIEW, COMPLETED, CANCELLED -> false;
        };
    }

    private static void requireActive(Task task) { if (!task.active) throw new InvalidOperation("Inactive task cannot be updated"); }

    private static View view(Task task) {
        return new View(task.getId(), task.code, task.name, task.description,
            task.project == null ? null : task.project.getId(), task.ownerDepartment.getId(),
            task.collaboratingDepartments.stream().map(Department::getId).collect(Collectors.toUnmodifiableSet()),
            task.assigneeLinks.stream().map(a -> a.employee.getId()).collect(Collectors.toUnmodifiableSet()),
            task.taskLead == null ? null : task.taskLead.getId(), task.dueDate, task.status, task.priority,
            task.active, task.approvedBy == null ? null : task.approvedBy.getId(), task.approvedAt);
    }
}
