package com.fraud.rulemanagement.repository;

import com.fraud.rulemanagement.entity.Rule;
import com.fraud.rulemanagement.enums.RuleStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RuleRepository extends JpaRepository<Rule, String> {

    List<Rule> findAllByOrderByCreatedAtDesc();

    List<Rule> findByStatusOrderByCreatedAtDesc(RuleStatus status);
}
