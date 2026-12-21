package com.slecic.slecic_management.document;

import com.slecic.slecic_management.employee.Employee;
import com.slecic.slecic_management.security.account.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "document_shares", uniqueConstraints = @UniqueConstraint(name = "uk_document_share_permission", columnNames = {"document_id", "employee_id", "permission"}))
public class DocumentShare {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    public Document document;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    public Employee employee;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public DocumentPermission permission;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "granted_by_account_id", nullable = false)
    public UserAccount grantedBy;
    @Column(name = "created_at", nullable = false)
    public LocalDateTime createdAt;
    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); }
}
