package com.fraud.rulemanagement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class DeploymentRuleId implements Serializable {

    @Column(name = "deployment_id")
    private Long deploymentId;

    @Column(name = "rule_id", length = 36)
    private String ruleId;
}
