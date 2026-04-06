package com.opcd.common.service;

import com.opcd.common.entity.AuditHistory;
import com.opcd.common.entity.AuditHistory.Action;
import com.opcd.common.repository.AuditHistoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditHistoryRepository auditHistoryRepository;

    public AuditService(AuditHistoryRepository auditHistoryRepository) {
        this.auditHistoryRepository = auditHistoryRepository;
    }

    public void log(String entityType, String entityId, Action action, String performedBy, String details) {
        log.info("Audit: {} {} on {}:{} by {}", action, details, entityType, entityId, performedBy);
        auditHistoryRepository.save(new AuditHistory(entityType, entityId, action, performedBy, details));
    }

    public List<AuditHistory> getHistoryForEntity(String entityType, String entityId) {
        return auditHistoryRepository.findByEntityTypeAndEntityIdOrderByCreatedAtDesc(entityType, entityId);
    }

    public List<AuditHistory> getHistoryByUser(String performedBy) {
        return auditHistoryRepository.findByPerformedByOrderByCreatedAtDesc(performedBy);
    }
}
