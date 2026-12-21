package com.slecic.slecic_management.security.assignment;

import com.slecic.slecic_management.department.Department;
import com.slecic.slecic_management.employee.Employee;
import com.slecic.slecic_management.security.role.SystemRole;
import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "employee_role_assignments")
public class EmployeeRoleAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    public Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "role_id", nullable = false)
    public SystemRole role;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    public Department department;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by")
    public Employee assignedBy;

    @Column(name = "assigned_at", nullable = false)
    public LocalDateTime assignedAt;

    @Column(name = "start_date", nullable = false)
    public LocalDate startDate;

    @Column(name = "end_date")
    public LocalDate endDate;

    @Column(name = "revoked_at")
    public LocalDateTime revokedAt;

    @PrePersist
    void create() {
        assignedAt = LocalDateTime.now();
    }
}
