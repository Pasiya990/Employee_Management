
package com.slecic.slecic_management.security.audit;

import com.slecic.slecic_management.employee.Employee;
import com.slecic.slecic_management.security.account.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "security_audit_events")
public class SecurityAuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_account_id")
    public UserAccount actor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_account_id")
    public UserAccount subjectAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_employee_id")
    public Employee subjectEmployee;

    @Column(name = "event_type", nullable = false, length = 100)
    public String eventType;

    @Column(name = "resource_type", length = 50)
    public String resourceType;

    @Column(name = "resource_id")
    public Long resourceId;

    @Column(length = 500)
    public String details;

    @Column(name = "occurred_at", nullable = false)
    public LocalDateTime occurredAt;

    @PrePersist
    void create() {
        occurredAt = LocalDateTime.now();
    }
}
