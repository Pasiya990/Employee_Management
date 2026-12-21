package com.slecic.slecic_management.project;

import com.slecic.slecic_management.common.exception.Conflict;
import com.slecic.slecic_management.common.exception.InvalidOperation;
import com.slecic.slecic_management.common.exception.MissingResource;
import com.slecic.slecic_management.department.Department;
import com.slecic.slecic_management.department.DepartmentRepository;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import com.slecic.slecic_management.security.auth.CurrentUserService;
import com.slecic.slecic_management.security.authorization.ProjectAccessService;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

    private final ProjectRepository projects;
    private final DepartmentRepository departments;
    private final ProjectAccessService access;
    private final CurrentUserService current;
    private final SecurityAuditService audit;

    public ProjectService(ProjectRepository projects, DepartmentRepository departments,
        ProjectAccessService access, CurrentUserService current, SecurityAuditService audit) {
        this.projects = projects;
        this.departments = departments;
        this.access = access;
        this.current = current;
        this.audit = audit;
    }

    public record CreateRequest(@NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 50) String code, @Size(max = 2000) String description,
        @Size(max = 4000) String objectives, @NotNull Long ownerDepartmentId,
        @NotEmpty Set<@NotNull Long> participatingDepartmentIds, @NotNull LocalDate startDate,
        @NotNull LocalDate expectedEndDate, LocalDate actualCompletionDate,
        @NotNull ProjectStatus status) {}

    public record UpdateRequest(@NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 50) String code, @Size(max = 2000) String description,
        @Size(max = 4000) String objectives, @NotNull Long ownerDepartmentId,
        @NotNull LocalDate startDate, @NotNull LocalDate expectedEndDate,
        LocalDate actualCompletionDate) {}

    public record DepartmentRequest(@NotEmpty Set<@NotNull Long> departmentIds) {}

    public record View(Long id, String name, String code, String description, String objectives,
        Long ownerDepartmentId, String ownerDepartmentName, Set<DepartmentView> participatingDepartments,
        LocalDate startDate, LocalDate expectedEndDate, LocalDate actualCompletionDate,
        ProjectStatus status, boolean active) {}

    public record DepartmentView(Long id, String code, String name) {}

    @Transactional(readOnly = true)
    public Page<View> list(String search, ProjectStatus status, Long departmentId, int page, int size) {
        Set<Long> visible = access.visibleDepartmentIds();
        boolean global = access.organizationWide();
        Specification<Project> spec = (root, query, cb) -> {
            var predicate = cb.conjunction();
            predicate = cb.and(predicate, cb.isTrue(root.get("active")));
            if (status != null) predicate = cb.and(predicate, cb.equal(root.get("status"), status));
            if (search != null && !search.isBlank()) {
                String term = "%" + search.toLowerCase(Locale.ROOT) + "%";
                predicate = cb.and(predicate, cb.or(cb.like(cb.lower(root.get("name")), term),
                    cb.like(cb.lower(root.get("code")), term)));
            }
            Set<Long> scope = new HashSet<>(visible);
            if (departmentId != null) {
                if (!global && !visible.contains(departmentId)) scope.clear();
                else scope.retainAll(Set.of(departmentId));
            }
            if (!global) {
                var subquery = query.subquery(Long.class);
                var projectDepartment = subquery.from(Project.class);
                var joinedDepartment = projectDepartment.join("participatingDepartments");
                subquery.select(projectDepartment.get("id"))
                    .where(cb.equal(projectDepartment.get("id"), root.get("id")),
                        joinedDepartment.get("id").in(scope.isEmpty() ? Set.of(-1L) : scope));
                predicate = cb.and(predicate, cb.or(
                    root.get("ownerDepartment").get("id").in(scope.isEmpty() ? Set.of(-1L) : scope),
                    cb.exists(subquery)));
            } else if (departmentId != null) {
                var subquery = query.subquery(Long.class);
                var projectDepartment = subquery.from(Project.class);
                var joinedDepartment = projectDepartment.join("participatingDepartments");
                subquery.select(projectDepartment.get("id"))
                    .where(cb.equal(projectDepartment.get("id"), root.get("id")),
                        cb.equal(joinedDepartment.get("id"), departmentId));
                predicate = cb.and(predicate, cb.or(
                    cb.equal(root.get("ownerDepartment").get("id"), departmentId),
                    cb.exists(subquery)));
            }
            return predicate;
        };
        return projects.findAll(spec, PageRequest.of(page, size,
            Sort.by("name").ascending().and(Sort.by("id")))).map(ProjectService::view);
    }

    @Transactional(readOnly = true)
    public View get(Long id) {
        Project project = getProject(id);
        access.assertCanView(project);
        return view(project);
    }

    @Transactional
    public View create(CreateRequest request) {
        validateDates(request.startDate(), request.expectedEndDate(), request.status(),
            request.actualCompletionDate());
        Set<Long> ids = new HashSet<>(request.participatingDepartmentIds());
        if (!ids.contains(request.ownerDepartmentId())) {
            throw new InvalidOperation("Owning department must participate in the project");
        }
        access.assertCanManageDepartments(ids);
        if (projects.existsByCodeIgnoreCase(request.code().trim())) throw new Conflict("Project code already exists");
        Project project = new Project();
        project.name = request.name().trim();
        project.code = request.code().trim();
        project.description = request.description();
        project.objectives = request.objectives();
        project.ownerDepartment = requireActiveDepartment(request.ownerDepartmentId());
        project.participatingDepartments = resolveDepartments(ids).stream()
            .filter(department -> !department.id.equals(project.ownerDepartment.id))
            .collect(Collectors.toCollection(LinkedHashSet::new));
        project.startDate = request.startDate();
        project.expectedEndDate = request.expectedEndDate();
        project.actualCompletionDate = request.actualCompletionDate();
        project.status = request.status();
        Project saved = projects.saveAndFlush(project);
        record("PROJECT_CREATED", saved, "code=" + saved.code + ";ownerDepartmentId=" + saved.ownerDepartment.id);
        return view(saved);
    }

    @Transactional
    public View update(Long id, UpdateRequest request) {
        Project project = getProject(id);
        access.assertCanManage(project);
        if (!project.active) throw new InvalidOperation("Inactive project cannot be updated");
        validateDates(request.startDate(), request.expectedEndDate(), project.status,
            request.actualCompletionDate());
        if (projects.existsByCodeIgnoreCaseAndIdNot(request.code().trim(), id)) throw new Conflict("Project code already exists");
        Department newOwner = requireActiveDepartment(request.ownerDepartmentId());
        Set<Long> requestedScope = project.participatingDepartments.stream()
            .map(department -> department.id).collect(Collectors.toSet());
        requestedScope.add(newOwner.id);
        access.assertCanManageDepartments(requestedScope);
        Long previousOwner = project.ownerDepartment.id;
        project.name = request.name().trim();
        project.code = request.code().trim();
        project.description = request.description();
        project.objectives = request.objectives();
        project.ownerDepartment = newOwner;
        boolean ownerWasParticipating = project.participatingDepartments.stream()
            .anyMatch(department -> department.id.equals(newOwner.id));
        project.participatingDepartments.add(newOwner);
        project.startDate = request.startDate();
        project.expectedEndDate = request.expectedEndDate();
        project.actualCompletionDate = request.actualCompletionDate();
        Project saved = projects.save(project);
        record("PROJECT_UPDATED", saved, "name=" + saved.name + ";code=" + saved.code);
        if (!previousOwner.equals(newOwner.id)) record("PROJECT_OWNER_CHANGED", saved,
            "fromDepartmentId=" + previousOwner + ";toDepartmentId=" + newOwner.id);
        if (!ownerWasParticipating) record("PROJECT_DEPARTMENT_ADDED", saved,
            "departmentId=" + newOwner.id + ";reason=owning department");
        return view(saved);
    }

    @Transactional
    public View setDepartments(Long id, DepartmentRequest request) {
        Project project = getProject(id);
        access.assertCanManage(project);
        if (!project.active) throw new InvalidOperation("Inactive project cannot be updated");
        Set<Long> requested = new HashSet<>(request.departmentIds());
        if (!requested.contains(project.ownerDepartment.id)) throw new InvalidOperation(
            "Owning department must remain a participating department");
        access.assertCanManageDepartments(requested);
        Set<Long> before = project.participatingDepartments.stream().map(d -> d.id).collect(Collectors.toSet());
        Set<Department> resolved = resolveDepartments(requested).stream()
            .filter(department -> !department.id.equals(project.ownerDepartment.id))
            .collect(Collectors.toCollection(LinkedHashSet::new));
        project.participatingDepartments.clear();
        project.participatingDepartments.addAll(resolved);
        Project saved = projects.save(project);
        for (Long added : difference(requested, before)) record("PROJECT_DEPARTMENT_ADDED", saved, "departmentId=" + added);
        for (Long removed : difference(before, requested)) record("PROJECT_DEPARTMENT_REMOVED", saved, "departmentId=" + removed);
        return view(saved);
    }

    @Transactional
    public View changeStatus(Long id, ProjectStatus status, LocalDate completionDate) {
        Project project = getProject(id);
        access.assertCanManage(project);
        if (!project.active) throw new InvalidOperation("Inactive project cannot be updated");
        if (!canTransition(project.status, status)) throw new InvalidOperation(
            "Project status transition is not allowed");
        LocalDate actual = status == ProjectStatus.COMPLETED ? completionDate : null;
        validateDates(project.startDate, project.expectedEndDate, status, actual);
        ProjectStatus old = project.status;
        project.status = status;
        project.actualCompletionDate = actual;
        Project saved = projects.save(project);
        record("PROJECT_STATUS_CHANGED", saved, "from=" + old + ";to=" + status);
        return view(saved);
    }

    @Transactional
    public View deactivate(Long id) {
        Project project = getProject(id);
        access.assertCanManage(project);
        if (project.active) {
            project.active = false;
            projects.save(project);
            record("PROJECT_DEACTIVATED", project, "status=" + project.status);
        }
        return view(project);
    }

    private Project getProject(Long id) {
        return projects.findDetailedById(id).orElseThrow(() -> new MissingResource("Project not found"));
    }

    private Department requireActiveDepartment(Long id) {
        Department department = departments.findById(id)
            .orElseThrow(() -> new MissingResource("Department not found"));
        if (!department.active) throw new InvalidOperation("Inactive department cannot participate in a project");
        return department;
    }

    private Set<Department> resolveDepartments(Set<Long> ids) {
        Set<Department> result = new LinkedHashSet<>();
        for (Long id : ids) result.add(requireActiveDepartment(id));
        return result;
    }

    private void record(String type, Project project, String details) {
        audit.record(type, current.require().accountId(), null, null,
            "projectId=" + project.id + ";" + details);
    }

    private static Set<Long> difference(Set<Long> left, Set<Long> right) {
        Set<Long> difference = new HashSet<>(left);
        difference.removeAll(right);
        return difference;
    }

    private static void validateDates(LocalDate start, LocalDate end, ProjectStatus status,
        LocalDate completion) {
        if (end.isBefore(start)) throw new InvalidOperation("Expected end date cannot precede start date");
        if (status == ProjectStatus.COMPLETED && completion == null) throw new InvalidOperation(
            "Completed projects require an actual completion date");
        if (status != ProjectStatus.COMPLETED && completion != null) throw new InvalidOperation(
            "Only completed projects may have an actual completion date");
        if (completion != null && completion.isBefore(start)) throw new InvalidOperation(
            "Actual completion date cannot precede project start date");
    }

    private static boolean canTransition(ProjectStatus from, ProjectStatus to) {
        if (from == to) return true;
        return switch (from) {
            case PLANNED -> to == ProjectStatus.ACTIVE || to == ProjectStatus.CANCELLED;
            case ACTIVE -> to == ProjectStatus.ON_HOLD || to == ProjectStatus.COMPLETED || to == ProjectStatus.CANCELLED;
            case ON_HOLD -> to == ProjectStatus.ACTIVE || to == ProjectStatus.CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }

    private static View view(Project project) {
        Set<DepartmentView> participating = new LinkedHashSet<>(project.participatingDepartments.stream()
            .map(department -> new DepartmentView(department.id, department.code, department.name))
            .toList());
        participating.add(new DepartmentView(project.ownerDepartment.id, project.ownerDepartment.code,
            project.ownerDepartment.name));
        return new View(project.id, project.name, project.code, project.description, project.objectives,
            project.ownerDepartment.id, project.ownerDepartment.name, participating, project.startDate,
            project.expectedEndDate, project.actualCompletionDate, project.status, project.active);
    }
}
