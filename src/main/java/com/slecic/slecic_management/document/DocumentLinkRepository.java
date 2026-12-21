package com.slecic.slecic_management.document;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentLinkRepository extends JpaRepository<DocumentLink, Long> {
    List<DocumentLink> findByDocumentId(Long documentId);
    Optional<DocumentLink> findByDocumentIdAndResourceTypeAndResourceId(Long documentId, DocumentResourceType type, Long resourceId);
}
