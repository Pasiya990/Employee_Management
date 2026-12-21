package com.slecic.slecic_management.membership;

import com.slecic.slecic_management.department.Department;
import com.slecic.slecic_management.employee.Employee;
import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "employee_department_memberships")
public class EmployeeDepartmentMembership {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    public Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    public Department department;

    @Column(name = "start_date", nullable = false)
    public LocalDate startDate;

    @Column(name = "end_date")
    public LocalDate endDate;

    @Column(name = "is_primary", nullable = false)
    public boolean primary = true;

    @Column(name = "transfer_reason", length = 500)
    public String transferReason;

    @Column(name = "created_at", nullable = false)
    public LocalDateTime createdAt;

    @PrePersist
    void create() {
        createdAt = LocalDateTime.now();
    }
}
