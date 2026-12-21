package com.slecic.slecic_management.security.permission;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PermissionRepository extends JpaRepository<Permission, Long> {
    List<Permission> findAllByOrderByModuleAscCodeAsc();
    List<Permission> findByIdIn(Collection<Long> ids);
}
