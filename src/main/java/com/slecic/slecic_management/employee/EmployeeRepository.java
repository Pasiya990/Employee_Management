package com.slecic.slecic_management.employee;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmployeeRepository
    extends JpaRepository<Employee, Long>, JpaSpecificationExecutor<Employee>
{
    boolean existsByEmployeeNumberAndIdNot(String v, Long id);
    boolean existsByEmailAndIdNot(String v, Long id);
    Optional<Employee> findByEmailIgnoreCase(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Employee e where e.id=:id")
    Optional<Employee> lockById(@Param("id") Long id);
}
