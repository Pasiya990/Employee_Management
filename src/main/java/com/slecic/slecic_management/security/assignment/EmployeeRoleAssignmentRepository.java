package com.slecic.slecic_management.security.assignment;

import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface EmployeeRoleAssignmentRepository
    extends JpaRepository<EmployeeRoleAssignment, Long>
{
    @Query(
        "select distinct a from EmployeeRoleAssignment a join fetch a.role r left join fetch r.rolePermissions rp left join fetch rp.permission where a.employee.id=:employeeId and a.startDate<=:today and (a.endDate is null or a.endDate>=:today) and a.revokedAt is null and r.active=true"
    )
    List<EmployeeRoleAssignment> findEffectiveForEmployee(
        @Param("employeeId") Long employeeId,
        @Param("today") LocalDate today
    );

    @Query(
        "select a from EmployeeRoleAssignment a join fetch a.role r left join fetch a.department where a.employee.id=:employeeId order by a.startDate desc"
    )
    List<EmployeeRoleAssignment> findHistoryForEmployee(@Param("employeeId") Long employeeId);

    boolean existsByEmployeeIdAndRoleIdAndDepartmentIdAndEndDateIsNullAndRevokedAtIsNull(
        Long employeeId,
        Long roleId,
        Long departmentId
    );

    @Query(
        "select case when count(a)>0 then true else false end from EmployeeRoleAssignment a join UserAccount u on u.employee.id=a.employee.id where a.role.code=:code and a.role.active=true and a.revokedAt is null and a.endDate is null and a.startDate<=:today and a.employee.employmentStatus=com.slecic.slecic_management.employee.EmploymentStatus.ACTIVE and u.accountStatus=com.slecic.slecic_management.security.account.AccountStatus.ACTIVE"
    )
    boolean existsActiveRole(@Param("code") String code, @Param("today") LocalDate today);

    @Query(
        "select count(a) from EmployeeRoleAssignment a join UserAccount u on u.employee.id=a.employee.id where a.role.code=:code and a.revokedAt is null and a.startDate<=:today and (a.endDate is null or a.endDate>=:today) and a.role.active=true and a.employee.employmentStatus=com.slecic.slecic_management.employee.EmploymentStatus.ACTIVE and u.accountStatus=com.slecic.slecic_management.security.account.AccountStatus.ACTIVE"
    )
    long countEffectiveRole(@Param("code") String code, @Param("today") LocalDate today);
}
