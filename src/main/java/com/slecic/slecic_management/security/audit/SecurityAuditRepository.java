
package com.slecic.slecic_management.security.audit;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SecurityAuditRepository
    extends JpaRepository<SecurityAuditEvent, Long>,
            JpaSpecificationExecutor<SecurityAuditEvent> {
}
