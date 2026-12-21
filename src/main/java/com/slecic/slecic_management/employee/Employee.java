package com.slecic.slecic_management.employee;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "employees")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long getId() { return id; }

    @Column(name = "employee_number", nullable = false, length = 50, unique = true)
    public String employeeNumber;

    @Column(name = "first_name", nullable = false, length = 100)
    public String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    public String lastName;

    @Column(nullable = false, length = 255, unique = true)
    public String email;

    @Column(length = 30)
    public String phone;

    @Column(name = "job_title", length = 150)
    public String jobTitle;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_status", nullable = false, length = 30)
    public EmploymentStatus employmentStatus;

    @Column(name = "date_joined", nullable = false)
    public LocalDate dateJoined;

    @Column(name = "date_left")
    public LocalDate dateLeft;

    @Column(name = "created_at", nullable = false)
    public LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    public LocalDateTime updatedAt;

    @PrePersist
    void create() {
        createdAt = updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    void update() {
        updatedAt = LocalDateTime.now();
    }
}
