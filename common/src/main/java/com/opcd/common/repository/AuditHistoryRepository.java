package com.opcd.common.repository;

import com.opcd.common.entity.AuditHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditHistoryRepository extends JpaRepository<AuditHistory, Long> {

    List<AuditHistory> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, String entityId);

    List<AuditHistory> findByPerformedByOrderByCreatedAtDesc(String performedBy);
}
