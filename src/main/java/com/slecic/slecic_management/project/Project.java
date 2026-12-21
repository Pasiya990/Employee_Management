package com.slecic.slecic_management.project;

import com.slecic.slecic_management.department.Department;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "projects")
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long getId() { return id; }

    @Column(nullable = false, length = 200)
    public String name;

    @Column(nullable = false, length = 50, unique = true)
    public String code;

    @Column(length = 2000)
    public String description;

    @Column(length = 4000)
    public String objectives;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_department_id", nullable = false)
    public Department ownerDepartment;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "project_departments",
        joinColumns = @JoinColumn(name = "project_id"),
        inverseJoinColumns = @JoinColumn(name = "department_id")
    )
    public Set<Department> participatingDepartments = new LinkedHashSet<>();

    @Column(name = "start_date", nullable = false)
    public LocalDate startDate;

    @Column(name = "expected_end_date", nullable = false)
    public LocalDate expectedEndDate;

    @Column(name = "actual_completion_date")
    public LocalDate actualCompletionDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    public ProjectStatus status;

    @Column(name = "is_active", nullable = false)
    public boolean active = true;

    @Column(name = "created_at", nullable = false)
    public LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    public LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
