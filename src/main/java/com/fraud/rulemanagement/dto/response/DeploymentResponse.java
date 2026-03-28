package com.fraud.rulemanagement.dto.response;

import com.fraud.rulemanagement.enums.DeploymentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentResponse {
    private Long id;
    private String deploymentName;
    private LocalDateTime deployedAt;
    private String deployedBy;
    private String gitCommitHash;
    private DeploymentStatus status;
    private Integer ruleCount;
    private String errorMessage;
    private List<DeploymentRuleItem> rules;

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DeploymentRuleItem {
        private String ruleId;
        private String ruleName;
    }
}
