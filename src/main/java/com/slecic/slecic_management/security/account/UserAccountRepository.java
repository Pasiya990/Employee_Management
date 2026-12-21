package com.slecic.slecic_management.security.account;

import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    @EntityGraph(attributePaths = "employee")
    Optional<UserAccount> findByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = "employee")
    Optional<UserAccount> findById(Long id);

    @EntityGraph(attributePaths = "employee")
    org.springframework.data.domain.Page<UserAccount> findAllBy(
        org.springframework.data.domain.Pageable pageable
    );

    boolean existsByEmployeeId(Long employeeId);
    boolean existsByEmailIgnoreCase(String email);
    Optional<UserAccount> findByEmployeeId(Long employeeId);
}
