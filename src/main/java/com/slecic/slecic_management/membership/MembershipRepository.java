package com.slecic.slecic_management.membership;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MembershipRepository extends JpaRepository<EmployeeDepartmentMembership, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        "select e from EmployeeDepartmentMembership e where e.employee.id=:id and e.endDate is null"
    )
    Optional<EmployeeDepartmentMembership> findCurrentForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = "department")
    List<EmployeeDepartmentMembership> findByEmployeeIdOrderByStartDateDesc(Long id);

    List<EmployeeDepartmentMembership> findByEmployeeIdAndEndDateIsNull(Long id);
}
