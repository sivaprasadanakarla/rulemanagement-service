package com.fraud.rulemanagement.repository;

import com.fraud.rulemanagement.entity.Deployment;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeploymentRepository extends JpaRepository<Deployment, Long> {

    List<Deployment> findAllByOrderByDeployedAtDesc(Pageable pageable);

    List<Deployment> findAllByOrderByDeployedAtDesc();
}
