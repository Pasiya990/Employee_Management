package com.slecic.slecic_management.organization;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/organization")
public class OrganizationController {

    private final OrganizationRepository repo;

    public OrganizationController(OrganizationRepository r) {
        repo = r;
    }

    public record Body(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 50) String code,
        @Size(max = 500) String address,
        @Email @Size(max = 255) String contactEmail,
        @Size(max = 30) String contactPhone
    ) {}

    public record View(
        Long id,
        String name,
        String code,
        String address,
        String contactEmail,
        String contactPhone,
        boolean active
    ) {
        static View of(Organization o) {
            return new View(
                o.id,
                o.name,
                o.code,
                o.address,
                o.contactEmail,
                o.contactPhone,
                o.active
            );
        }
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ORGANIZATION_VIEW')")
    public View get() {
        return View.of(
            repo
                .findFirstByActiveTrue()
                .orElseThrow(() ->
                    new com.slecic.slecic_management.common.exception.MissingResource(
                        "Active organization not found"
                    )
                )
        );
    }

    @PutMapping
    @PreAuthorize("hasAuthority('ORGANIZATION_MANAGE')")
    public View put(@Valid @RequestBody Body b) {
        Organization o = repo.findFirstByActiveTrue().orElseGet(Organization::new);
        if (
            o.id != null && repo.existsByCodeAndIdNot(b.code(), o.id)
        ) throw new com.slecic.slecic_management.common.exception.Conflict(
            "Organization code already exists"
        );
        o.name = b.name();
        o.code = b.code();
        o.address = b.address();
        o.contactEmail = b.contactEmail();
        o.contactPhone = b.contactPhone();
        o.active = true;
        return View.of(repo.save(o));
    }
}
