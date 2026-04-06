package com.opcd.common.service;

import com.opcd.common.entity.AuditHistory;
import com.opcd.common.entity.AuditHistory.Action;
import com.opcd.common.repository.AuditHistoryRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuditService {

    private final AuditHistoryRepository auditHistoryRepository;

    public AuditService(AuditHistoryRepository auditHistoryRepository) {
        this.auditHistoryRepository = auditHistoryRepository;
    }

    public void log(String entityType, String entityId, Action action, String performedBy, String details) {
        auditHistoryRepository.save(new AuditHistory(entityType, entityId, action, performedBy, details));
    }

    public List<AuditHistory> getHistoryForEntity(String entityType, String entityId) {
        return auditHistoryRepository.findByEntityTypeAndEntityIdOrderByCreatedAtDesc(entityType, entityId);
    }

    public List<AuditHistory> getHistoryByUser(String performedBy) {
        return auditHistoryRepository.findByPerformedByOrderByCreatedAtDesc(performedBy);
    }
}
