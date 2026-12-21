package com.slecic.slecic_management.security.audit;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SecurityAuditRepository extends JpaRepository<SecurityAuditEvent, Long> {}
