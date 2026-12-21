package com.slecic.slecic_management.security.role;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemRoleRepository extends JpaRepository<SystemRole, Long> {
    Optional<SystemRole> findByCode(String code);
    boolean existsByCode(String code);
    List<SystemRole> findAllByActiveTrueOrderByName();
}
