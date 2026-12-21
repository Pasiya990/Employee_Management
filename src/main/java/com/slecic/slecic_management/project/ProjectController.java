package com.slecic.slecic_management.project;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/v1/projects")
public class ProjectController {

    private final ProjectService projects;

    public ProjectController(ProjectService projects) {
        this.projects = projects;
    }

    public record StatusRequest(@NotNull ProjectStatus status, LocalDate actualCompletionDate) {}

    @GetMapping
    @PreAuthorize("hasAuthority('PROJECT_VIEW')")
    public Page<ProjectService.View> list(@RequestParam(required = false) String search,
        @RequestParam(required = false) ProjectStatus status,
        @RequestParam(required = false) Long departmentId,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return projects.list(search, status, departmentId, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PROJECT_VIEW')")
    public ProjectService.View get(@PathVariable Long id) {
        return projects.get(id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PROJECT_CREATE')")
    public ProjectService.View create(@Valid @RequestBody ProjectService.CreateRequest request) {
        return projects.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PROJECT_UPDATE')")
    public ProjectService.View update(@PathVariable Long id,
        @Valid @RequestBody ProjectService.UpdateRequest request) {
        return projects.update(id, request);
    }

    @PutMapping("/{id}/departments")
    @PreAuthorize("hasAuthority('PROJECT_UPDATE')")
    public ProjectService.View departments(@PathVariable Long id,
        @Valid @RequestBody ProjectService.DepartmentRequest request) {
        return projects.setDepartments(id, request);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('PROJECT_UPDATE')")
    public ProjectService.View status(@PathVariable Long id,
        @Valid @RequestBody StatusRequest request) {
        return projects.changeStatus(id, request.status(), request.actualCompletionDate());
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('PROJECT_DELETE')")
    public ProjectService.View deactivate(@PathVariable Long id) {
        return projects.deactivate(id);
    }
}
