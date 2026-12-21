package com.slecic.slecic_management.department;

import com.slecic.slecic_management.common.exception.*;
import com.slecic.slecic_management.organization.Organization;
import com.slecic.slecic_management.organization.OrganizationRepository;
import com.slecic.slecic_management.security.authorization.DepartmentAccessService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Set;
import org.springframework.data.domain.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/v1/departments")
public class DepartmentController {

    private final DepartmentRepository repo;
    private final OrganizationRepository orgs;
    private final DepartmentAccessService access;

    public DepartmentController(
        DepartmentRepository r,
        OrganizationRepository o,
        DepartmentAccessService a
    ) {
        repo = r;
        orgs = o;
        access = a;
    }

    public record Body(
        @NotNull Long organizationId,
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 50) String code,
        @Size(max = 500) String description
    ) {}

    public record View(
        Long id,
        Long organizationId,
        String name,
        String code,
        String description,
        boolean active
    ) {
        static View of(Department d) {
            return new View(d.id, d.organization.id, d.name, d.code, d.description, d.active);
        }
    }

    @GetMapping
    @PreAuthorize("hasAuthority('DEPARTMENT_VIEW')")
    public Page<View> list(
        @RequestParam(required = false) Boolean active,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        boolean global = access.organizationWide();
        Set<Long> scopes = access.permittedDepartments();
        return repo
            .findAll(
                (root, q, cb) -> {
                    var p =
                        active == null ? cb.conjunction() : cb.equal(root.get("active"), active);
                    if (!global) p = cb.and(p, root.get("id").in(scopes));
                    return p;
                },
                PageRequest.of(page, size, Sort.by("name", "id"))
            )
            .map(View::of);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('DEPARTMENT_VIEW')")
    public View get(@PathVariable Long id) {
        access.assertCanAccess(id);
        return View.of(
            repo.findById(id).orElseThrow(() -> new MissingResource("Department not found"))
        );
    }

    @PostMapping
    @PreAuthorize("hasAuthority('DEPARTMENT_CREATE')")
    public ResponseEntity<View> create(@Valid @RequestBody Body b) {
        return ResponseEntity.status(201).body(View.of(fill(new Department(), b)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('DEPARTMENT_UPDATE','DEPARTMENT_MANAGE')")
    public View update(@PathVariable Long id, @Valid @RequestBody Body b) {
        access.assertCanAccess(id);
        Department d = repo
            .findById(id)
            .orElseThrow(() -> new MissingResource("Department not found"));
        if (
            !access.organizationWide() && !d.organization.id.equals(b.organizationId())
        ) throw new org.springframework.security.access.AccessDeniedException("Access denied");
        return View.of(fill(d, b));
    }

    private Department fill(Department d, Body b) {
        Organization org = orgs
            .findById(b.organizationId())
            .orElseThrow(() -> new MissingResource("Organization not found"));
        if (
            repo.existsByOrganizationIdAndCodeAndIdNot(org.id, b.code(), d.id == null ? 0L : d.id)
        ) throw new Conflict("Department code already exists in organization");
        d.organization = org;
        d.name = b.name();
        d.code = b.code();
        d.description = b.description();
        return repo.save(d);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('DEPARTMENT_DEACTIVATE')")
    public View status(@PathVariable Long id, @Valid @RequestBody Status b) {
        access.assertCanAccess(id);
        Department d = repo
            .findById(id)
            .orElseThrow(() -> new MissingResource("Department not found"));
        d.active = b.active();
        return View.of(repo.save(d));
    }

    public record Status(@NotNull Boolean active) {}
}
