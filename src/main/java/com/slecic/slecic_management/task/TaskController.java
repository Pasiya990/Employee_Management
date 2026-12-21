package com.slecic.slecic_management.task;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/v1/tasks")
public class TaskController {

    private final TaskService tasks;

    public TaskController(TaskService tasks) { this.tasks = tasks; }

    public record StatusRequest(@jakarta.validation.constraints.NotNull TaskStatus status,
        @Size(max = 500) String comment) {}
    public record CommentRequest(@Size(max = 500) String comment) {}

    @GetMapping
    @PreAuthorize("hasAuthority('TASK_VIEW')")
    public Page<TaskService.View> list(@RequestParam(required = false) String search,
        @RequestParam(required = false) TaskStatus status,
        @RequestParam(required = false) TaskPriority priority,
        @RequestParam(required = false) Long departmentId,
        @RequestParam(required = false) Long projectId,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return tasks.list(search, status, priority, departmentId, projectId, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('TASK_VIEW')")
    public TaskService.View get(@PathVariable Long id) { return tasks.get(id); }

    @PostMapping
    @PreAuthorize("hasAuthority('TASK_CREATE')")
    public TaskService.View create(@Valid @RequestBody TaskService.CreateRequest request) { return tasks.create(request); }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('TASK_UPDATE')")
    public TaskService.View update(@PathVariable Long id, @Valid @RequestBody TaskService.UpdateRequest request) { return tasks.update(id, request); }

    @PutMapping("/{id}/collaboration")
    @PreAuthorize("hasAuthority('TASK_ASSIGN')")
    public TaskService.View collaboration(@PathVariable Long id, @Valid @RequestBody TaskService.CollaborationRequest request) { return tasks.collaboration(id, request); }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('TASK_UPDATE')")
    public TaskService.View status(@PathVariable Long id, @Valid @RequestBody StatusRequest request) { return tasks.changeStatus(id, request.status(), request.comment()); }

    @PostMapping("/{id}/submit-for-review")
    @PreAuthorize("hasAuthority('TASK_SUBMIT')")
    public TaskService.View submit(@PathVariable Long id, @Valid @RequestBody CommentRequest request) { return tasks.submitForReview(id, request.comment()); }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('TASK_APPROVE')")
    public TaskService.View approve(@PathVariable Long id, @Valid @RequestBody CommentRequest request) { return tasks.approve(id, request.comment()); }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAuthority('TASK_REJECT')")
    public TaskService.View reject(@PathVariable Long id, @Valid @RequestBody CommentRequest request) { return tasks.reject(id, request.comment()); }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('TASK_UPDATE')")
    public TaskService.View deactivate(@PathVariable Long id) { return tasks.deactivate(id); }

    @GetMapping("/{id}/status-history")
    @PreAuthorize("hasAuthority('TASK_VIEW')")
    public java.util.List<TaskService.HistoryView> history(@PathVariable Long id) { return tasks.history(id); }
}
