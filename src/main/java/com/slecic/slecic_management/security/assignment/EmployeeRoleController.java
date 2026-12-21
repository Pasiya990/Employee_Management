package com.slecic.slecic_management.security.assignment;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/employees/{employeeId}/roles")
public class EmployeeRoleController {

    private final RoleAssignmentService service;

    public EmployeeRoleController(RoleAssignmentService s) {
        service = s;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_VIEW')")
    public List<RoleAssignmentService.View> history(@PathVariable Long employeeId) {
        return service.history(employeeId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_ASSIGN') and hasRole('SYSTEM_ADMIN')")
    public org.springframework.http.ResponseEntity<RoleAssignmentService.View> assign(
        @PathVariable Long employeeId,
        @Valid @RequestBody RoleAssignmentService.Request r
    ) {
        return org.springframework.http.ResponseEntity.status(201).body(
            service.assign(employeeId, r)
        );
    }

    @DeleteMapping("/{assignmentId}")
    @PreAuthorize("hasAuthority('ROLE_REVOKE') and hasRole('SYSTEM_ADMIN')")
    public RoleAssignmentService.View revoke(
        @PathVariable Long employeeId,
        @PathVariable Long assignmentId
    ) {
        return service.revoke(employeeId, assignmentId);
    }
}
