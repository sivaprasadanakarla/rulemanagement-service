package com.fraud.rulemanagement.dto.response;

import com.fraud.rulemanagement.enums.RuleStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class RuleResponse {
    private String id;
    private String ruleName;
    private String description;
    private String ruleJson;
    private String drlContent;
    private RuleStatus status;
    private Integer priority;
    private Boolean enabled;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private LocalDateTime submittedAt;
    private String approvedBy;
    private LocalDateTime approvedAt;
    private String rejectedBy;
    private LocalDateTime rejectedAt;
    private String rejectionReason;
    private LocalDateTime deployedAt;
    private String deployedBy;
}
