package com.slecic.slecic_management.document;

import com.slecic.slecic_management.security.account.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "document_versions", uniqueConstraints = @UniqueConstraint(name = "uk_document_version_number", columnNames = {"document_id", "version_number"}))
public class DocumentVersion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    public Document document;
    @Column(name = "version_number", nullable = false)
    public int versionNumber;
    @Column(name = "original_filename", nullable = false, length = 255)
    public String originalFilename;
    @Column(name = "storage_key", nullable = false, unique = true, length = 36)
    public String storageKey;
    @Column(name = "media_type", nullable = false, length = 100)
    public String mediaType;
    @Column(name = "file_size", nullable = false)
    public long fileSize;
    @Column(nullable = false, length = 64)
    public String sha256;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_by_account_id", nullable = false)
    public UserAccount uploadedBy;
    @Column(name = "created_at", nullable = false)
    public LocalDateTime createdAt;
    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); }
}
