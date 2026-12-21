package com.slecic.slecic_management.document;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentShareRepository extends JpaRepository<DocumentShare, Long> {
    List<DocumentShare> findByDocumentId(Long documentId);
    boolean existsByDocumentIdAndEmployeeIdAndPermission(Long documentId, Long employeeId, DocumentPermission permission);
    java.util.Optional<DocumentShare> findByDocumentIdAndEmployeeIdAndPermission(Long documentId, Long employeeId, DocumentPermission permission);
}
