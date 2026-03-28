package com.fraud.rulemanagement.service;

import com.fraud.rulemanagement.entity.Deployment;
import com.fraud.rulemanagement.entity.Rule;

import java.util.List;

public interface RuleDeploymentService {

    /**
     * Deploys the given rules for the deployment.
     *
     * @param rules      the list of rules to deploy
     * @param deployment the deployment metadata
     * @return a deployment reference identifier (e.g. git commit hash or local deploy ID)
     */
    String deployRules(List<Rule> rules, Deployment deployment);

    /**
     * Rolls back any in-progress changes made during a failed deployment attempt.
     */
    void rollback();
}
