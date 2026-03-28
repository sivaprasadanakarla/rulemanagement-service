package com.fraud.rulemanagement.repository;

import com.fraud.rulemanagement.entity.DeploymentRule;
import com.fraud.rulemanagement.entity.DeploymentRuleId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeploymentRuleRepository extends JpaRepository<DeploymentRule, DeploymentRuleId> {

    List<DeploymentRule> findByIdDeploymentId(Long deploymentId);
}
