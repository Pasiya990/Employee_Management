package com.slecic.slecic_management.security.role;

import com.slecic.slecic_management.common.exception.*;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import com.slecic.slecic_management.security.auth.CurrentUserService;
import com.slecic.slecic_management.security.permission.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RoleManagementService {

    private final SystemRoleRepository roles;
    private final PermissionRepository permissions;
    private final RolePermissionRepository links;
    private final SecurityAuditService audit;
    private final CurrentUserService current;

    public RoleManagementService(
        SystemRoleRepository r,
        PermissionRepository p,
        RolePermissionRepository l,
        SecurityAuditService audit,
        CurrentUserService current
    ) {
        roles = r;
        permissions = p;
        links = l;
        this.audit = audit;
        this.current = current;
    }

    public record RoleView(
        Long id,
        String name,
        String code,
        String description,
        boolean systemRole,
        boolean active
    ) {}

    public record PermissionView(Long id, String code, String description, String module) {}

    @Transactional(readOnly = true)
    public List<RoleView> list() {
        return roles.findAll().stream().map(RoleManagementService::view).toList();
    }

    @Transactional(readOnly = true)
    public RoleView get(Long id) {
        return view(roles.findById(id).orElseThrow(() -> new MissingResource("Role not found")));
    }

    @Transactional
    public RoleView create(String name, String code, String description) {
        if (roles.existsByCode(code)) throw new Conflict("Role code already exists");
        SystemRole r = new SystemRole();
        r.name = name.trim();
        r.code = code.trim().toUpperCase(Locale.ROOT);
        r.description = description;
        r.active = true;
        r.systemRole = false;
        SystemRole saved = roles.save(r);
        var actor = current.require();
        audit.record("ROLE_CREATED", actor.accountId(), null, null, saved.code);
        return view(saved);
    }

    @Transactional
    public RoleView update(Long id, String name, String code, String description, Boolean active) {
        SystemRole r = roles.findById(id).orElseThrow(() -> new MissingResource("Role not found"));
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        if (
            r.systemRole &&
            (!r.code.equals(normalized) ||
                !r.name.equals(name.trim()) ||
                Boolean.FALSE.equals(active))
        ) throw new InvalidOperation(
            "Protected system role identity and active status cannot be changed"
        );
        if (!r.code.equals(normalized) && roles.existsByCode(normalized)) throw new Conflict(
            "Role code already exists"
        );
        r.name = name.trim();
        r.code = normalized;
        r.description = description;
        if (active != null) r.active = active;
        SystemRole saved = roles.save(r);
        var actor = current.require();
        audit.record("ROLE_UPDATED", actor.accountId(), null, null, saved.code);
        return view(saved);
    }

    @Transactional(readOnly = true)
    public List<PermissionView> permissions() {
        return permissions
            .findAllByOrderByModuleAscCodeAsc()
            .stream()
            .map(p -> new PermissionView(p.id, p.code, p.description, p.module))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<PermissionView> rolePermissions(Long id) {
        if (!roles.existsById(id)) throw new MissingResource("Role not found");
        return links
            .findByRoleId(id)
            .stream()
            .map(x -> x.permission)
            .map(p -> new PermissionView(p.id, p.code, p.description, p.module))
            .toList();
    }

    @Transactional
    public List<PermissionView> replacePermissions(Long roleId, List<Long> ids) {
        SystemRole role = roles
            .findById(roleId)
            .orElseThrow(() -> new MissingResource("Role not found"));
        if (!role.active) throw new InvalidOperation("Inactive role permissions cannot be changed");
        List<Permission> selected = permissions.findByIdIn(new HashSet<>(ids));
        if (selected.size() != new HashSet<>(ids).size()) throw new InvalidOperation(
            "One or more permissions do not exist"
        );
        if (role.code.equals("SYSTEM_ADMIN")) {
            if (
                selected
                    .stream()
                    .anyMatch(p ->
                        Set.of(
                            "EMPLOYEE_VIEW_ALL",
                            "PERFORMANCE_VIEW",
                            "REPORT_ORGANIZATION_VIEW",
                            "AUDIT_VIEW"
                        ).contains(p.code)
                    )
            ) throw new InvalidOperation(
                "Technical administrator cannot be granted confidential business access"
            );
            Set<String> required = Set.of(
                "USER_ACCOUNT_VIEW",
                "USER_ACCOUNT_CREATE",
                "USER_ACCOUNT_UPDATE",
                "USER_ACCOUNT_DISABLE",
                "USER_ACCOUNT_RESET_PASSWORD",
                "ROLE_VIEW",
                "ROLE_CREATE",
                "ROLE_UPDATE",
                "ROLE_ASSIGN",
                "ROLE_REVOKE",
                "PERMISSION_VIEW",
                "PERMISSION_MANAGE"
            );
            if (
                !selected
                    .stream()
                    .map(p -> p.code)
                    .collect(java.util.stream.Collectors.toSet())
                    .containsAll(required)
            ) throw new InvalidOperation(
                "Core system administrator permissions must remain assigned"
            );
        }
        if (
            Set.of("CHAIRMAN", "GENERAL_MANAGER").contains(role.code) &&
            selected
                .stream()
                .anyMatch(
                    p ->
                        p.code.startsWith("USER_ACCOUNT_") ||
                        p.code.startsWith("ROLE_") ||
                        p.code.startsWith("PERMISSION_")
                )
        ) throw new InvalidOperation(
            "Business roles cannot be granted technical administration permissions"
        );
        if (
            !role.systemRole &&
            selected
                .stream()
                .anyMatch(p ->
                    Set.of(
                        "ROLE_ASSIGN",
                        "PERMISSION_MANAGE",
                        "USER_ACCOUNT_CREATE",
                        "USER_ACCOUNT_DISABLE"
                    ).contains(p.code)
                )
        ) throw new InvalidOperation(
            "Protected security permissions cannot be assigned to custom roles"
        );
        links.deleteByRoleId(roleId);
        for (Permission p : selected) {
            RolePermission rp = new RolePermission();
            rp.role = role;
            rp.permission = p;
            links.save(rp);
        }
        var actor = current.require();
        audit.record(
            "ROLE_PERMISSIONS_REPLACED",
            actor.accountId(),
            null,
            null,
            role.code + ";count=" + selected.size()
        );
        return selected
            .stream()
            .map(p -> new PermissionView(p.id, p.code, p.description, p.module))
            .toList();
    }

    private static RoleView view(SystemRole r) {
        return new RoleView(r.id, r.name, r.code, r.description, r.systemRole, r.active);
    }
}
