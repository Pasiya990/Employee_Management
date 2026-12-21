package com.slecic.slecic_management.security.role;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class RoleController {

    private final RoleManagementService service;

    public RoleController(RoleManagementService s) {
        service = s;
    }

    public record RoleRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{1,99}") String code,
        @Size(max = 500) String description,
        Boolean active
    ) {}

    public record PermissionIds(@NotNull @Size(max = 100) List<@NotNull Long> permissionIds) {}

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('ROLE_VIEW')")
    public List<RoleManagementService.RoleView> list() {
        return service.list();
    }

    @GetMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('ROLE_VIEW')")
    public RoleManagementService.RoleView get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping("/roles")
    @PreAuthorize("hasAuthority('ROLE_CREATE')")
    public org.springframework.http.ResponseEntity<RoleManagementService.RoleView> create(
        @Valid @RequestBody RoleRequest r
    ) {
        return org.springframework.http.ResponseEntity.status(201).body(
            service.create(r.name(), r.code(), r.description())
        );
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('ROLE_UPDATE')")
    public RoleManagementService.RoleView update(
        @PathVariable Long id,
        @Valid @RequestBody RoleRequest r
    ) {
        return service.update(id, r.name(), r.code(), r.description(), r.active());
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('PERMISSION_VIEW')")
    public List<RoleManagementService.PermissionView> permissions() {
        return service.permissions();
    }

    @GetMapping("/roles/{id}/permissions")
    @PreAuthorize("hasAuthority('ROLE_VIEW')")
    public List<RoleManagementService.PermissionView> rolePermissions(@PathVariable Long id) {
        return service.rolePermissions(id);
    }

    @PutMapping("/roles/{id}/permissions")
    @PreAuthorize("hasAuthority('PERMISSION_MANAGE') and hasRole('SYSTEM_ADMIN')")
    public List<RoleManagementService.PermissionView> replace(
        @PathVariable Long id,
        @Valid @RequestBody PermissionIds r
    ) {
        return service.replacePermissions(id, r.permissionIds());
    }
}
