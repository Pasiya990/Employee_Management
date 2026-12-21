package com.slecic.slecic_management.document;

import com.slecic.slecic_management.security.account.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "document_links", uniqueConstraints = @UniqueConstraint(name = "uk_document_resource", columnNames = {"document_id", "resource_type", "resource_id"}))
public class DocumentLink {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    public Document document;
    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type", nullable = false, length = 20)
    public DocumentResourceType resourceType;
    @Column(name = "resource_id", nullable = false)
    public Long resourceId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "linked_by_account_id", nullable = false)
    public UserAccount linkedBy;
    @Column(name = "linked_at", nullable = false)
    public LocalDateTime linkedAt;
    @PrePersist void onCreate() { linkedAt = LocalDateTime.now(); }
}
