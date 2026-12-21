package com.slecic.slecic_management.department;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface DepartmentRepository
    extends JpaRepository<Department, Long>, JpaSpecificationExecutor<Department>
{
    boolean existsByOrganizationIdAndCodeAndIdNot(Long org, String code, Long id);
}
