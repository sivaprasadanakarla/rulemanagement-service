package com.fraud.rulemanagement.dto.response;

import com.fraud.rulemanagement.enums.AuditAction;
import com.fraud.rulemanagement.enums.RuleStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class AuditLogResponse {
    private Long id;
    private String ruleId;
    private AuditAction action;
    private String performedBy;
    private LocalDateTime performedAt;
    private RuleStatus oldStatus;
    private RuleStatus newStatus;
    private String comments;
}
