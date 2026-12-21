package com.slecic.slecic_management.organization;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {
    Optional<Organization> findFirstByActiveTrue();
    boolean existsByCodeAndIdNot(String code, Long id);
}
