package com.fraud.rulemanagement.repository;

import com.fraud.rulemanagement.entity.RuleAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RuleAuditLogRepository extends JpaRepository<RuleAuditLog, Long> {

    List<RuleAuditLog> findByRuleIdOrderByPerformedAtDesc(String ruleId);
}
