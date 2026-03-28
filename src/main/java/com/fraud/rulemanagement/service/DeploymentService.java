package com.fraud.rulemanagement.service;

import com.fraud.rulemanagement.dto.request.DeployRulesRequest;
import com.fraud.rulemanagement.dto.response.DeploymentResponse;
import com.fraud.rulemanagement.entity.Deployment;
import com.fraud.rulemanagement.entity.DeploymentRule;
import com.fraud.rulemanagement.entity.DeploymentRuleId;
import com.fraud.rulemanagement.entity.Rule;
import com.fraud.rulemanagement.enums.AuditAction;
import com.fraud.rulemanagement.enums.DeploymentStatus;
import com.fraud.rulemanagement.enums.RuleStatus;
import com.fraud.rulemanagement.exception.DeploymentException;
import com.fraud.rulemanagement.exception.InvalidStatusTransitionException;
import com.fraud.rulemanagement.exception.RuleNotFoundException;
import com.fraud.rulemanagement.repository.DeploymentRepository;
import com.fraud.rulemanagement.repository.DeploymentRuleRepository;
import com.fraud.rulemanagement.repository.RuleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeploymentService {

    private final DeploymentRepository deploymentRepository;
    private final DeploymentRuleRepository deploymentRuleRepository;
    private final RuleRepository ruleRepository;
    private final RuleLifecycleService ruleLifecycleService;
    private final RuleDeploymentService ruleDeploymentService;
    private final PlatformTransactionManager transactionManager;

    public DeploymentResponse deployApprovedRules(DeployRulesRequest request) {
        Deployment deployment = createInitialDeployment(request);
        List<Rule> rules = fetchAndValidateRules(request.getRuleIds());

        updateDeploymentStatus(deployment.getId(), DeploymentStatus.IN_PROGRESS, null, null);

        try {
            String deployRef = ruleDeploymentService.deployRules(rules, deployment);
            markSuccessAndUpdateRules(deployment.getId(), deployRef, rules, request.getDeployedBy());
            Deployment finalDeployment = deploymentRepository.findById(deployment.getId()).orElseThrow();
            log.info("Deployment {} completed successfully with {} rules", finalDeployment.getId(), rules.size());
            return mapDeployment(finalDeployment);
        } catch (Exception ex) {
            ruleDeploymentService.rollback();
            updateDeploymentStatus(deployment.getId(), DeploymentStatus.FAILED, null, ex.getMessage());
            log.error("Deployment {} failed: {}", deployment.getId(), ex.getMessage(), ex);
            throw new DeploymentException("Deployment failed: " + ex.getMessage(), ex);
        }
    }

    public List<DeploymentResponse> getDeploymentHistory(Integer limit) {
        List<Deployment> deployments = limit == null
            ? deploymentRepository.findAllByOrderByDeployedAtDesc()
            : deploymentRepository.findAllByOrderByDeployedAtDesc(PageRequest.of(0, limit));
        return deployments.stream().map(this::mapDeployment).toList();
    }

    public DeploymentResponse getDeploymentById(Long id) {
        Deployment deployment = deploymentRepository.findById(id)
            .orElseThrow(() -> new RuleNotFoundException("Deployment not found with id: " + id));
        return mapDeployment(deployment);
    }

    private Deployment createInitialDeployment(DeployRulesRequest request) {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        return tx.execute(status -> {
            Deployment deployment = Deployment.builder()
                .deploymentName("deploy-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH-mm-ss")))
                .deployedAt(LocalDateTime.now())
                .deployedBy(request.getDeployedBy())
                .status(DeploymentStatus.PENDING)
                .ruleCount(request.getRuleIds().size())
                .build();
            return deploymentRepository.save(deployment);
        });
    }

    private List<Rule> fetchAndValidateRules(List<String> ruleIds) {
        Set<String> distinctIds = ruleIds.stream().collect(Collectors.toSet());
        List<Rule> rules = ruleRepository.findAllById(distinctIds);

        if (rules.size() != distinctIds.size()) {
            Set<String> foundIds = rules.stream().map(Rule::getId).collect(Collectors.toSet());
            List<String> missing = distinctIds.stream().filter(id -> !foundIds.contains(id)).toList();
            throw new RuleNotFoundException("Some rules were not found: " + String.join(", ", missing));
        }

        List<String> invalidRules = rules.stream()
            .filter(rule -> rule.getStatus() != RuleStatus.APPROVED)
            .map(rule -> rule.getRuleName() + " (" + rule.getStatus() + ")")
            .toList();

        if (!invalidRules.isEmpty()) {
            throw new InvalidStatusTransitionException("Only APPROVED rules can be deployed. Invalid: " + String.join(", ", invalidRules));
        }

        List<String> missingDrl = rules.stream()
            .filter(rule -> rule.getDrlContent() == null || rule.getDrlContent().isBlank())
            .map(Rule::getRuleName)
            .toList();

        if (!missingDrl.isEmpty()) {
            throw new InvalidStatusTransitionException("Rules missing DRL content: " + String.join(", ", missingDrl));
        }

        return rules.stream().sorted(Comparator.comparing(Rule::getRuleName)).toList();
    }

    private void updateDeploymentStatus(Long deploymentId, DeploymentStatus status, String commitHash, String errorMessage) {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(st -> {
            Deployment deployment = deploymentRepository.findById(deploymentId).orElseThrow();
            deployment.setStatus(status);
            deployment.setGitCommitHash(commitHash);
            deployment.setErrorMessage(errorMessage);
            deploymentRepository.save(deployment);
        });
    }

    private void markSuccessAndUpdateRules(Long deploymentId, String commitHash, List<Rule> rules, String deployedBy) {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(st -> {
            Deployment deployment = deploymentRepository.findById(deploymentId).orElseThrow();
            deployment.setStatus(DeploymentStatus.SUCCESS);
            deployment.setGitCommitHash(commitHash);
            deployment.setErrorMessage(null);
            deploymentRepository.save(deployment);

            LocalDateTime now = LocalDateTime.now();
            for (Rule rule : rules) {
                Rule managed = ruleRepository.findById(rule.getId()).orElseThrow();
                RuleStatus oldStatus = managed.getStatus();
                managed.setStatus(RuleStatus.DEPLOYED);
                managed.setDeployedAt(now);
                managed.setDeployedBy(deployedBy);
                managed.setUpdatedAt(now);
                managed.setUpdatedBy(deployedBy);
                ruleRepository.save(managed);

                DeploymentRule link = DeploymentRule.builder()
                    .id(new DeploymentRuleId(deploymentId, managed.getId()))
                    .ruleName(managed.getRuleName())
                    .build();
                deploymentRuleRepository.save(link);

                ruleLifecycleService.logAudit(
                    managed.getId(),
                    AuditAction.DEPLOYED,
                    deployedBy,
                    oldStatus,
                    RuleStatus.DEPLOYED,
                    "Rule deployed via deployment " + deployment.getDeploymentName()
                );
            }
        });
    }

    private DeploymentResponse mapDeployment(Deployment deployment) {
        List<DeploymentRule> links = deploymentRuleRepository.findByIdDeploymentId(deployment.getId());
        List<DeploymentResponse.DeploymentRuleItem> rules = links.stream()
            .map(link -> DeploymentResponse.DeploymentRuleItem.builder()
                .ruleId(link.getId().getRuleId())
                .ruleName(link.getRuleName())
                .build())
            .toList();

        return DeploymentResponse.builder()
            .id(deployment.getId())
            .deploymentName(deployment.getDeploymentName())
            .deployedAt(deployment.getDeployedAt())
            .deployedBy(deployment.getDeployedBy())
            .gitCommitHash(deployment.getGitCommitHash())
            .status(deployment.getStatus())
            .ruleCount(deployment.getRuleCount())
            .errorMessage(deployment.getErrorMessage())
            .rules(rules)
            .build();
    }
}
