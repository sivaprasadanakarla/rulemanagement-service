package com.fraud.rulemanagement.service;

import com.fraud.rulemanagement.dto.request.ApproveRuleRequest;
import com.fraud.rulemanagement.dto.request.CreateRuleRequest;
import com.fraud.rulemanagement.dto.request.RejectRuleRequest;
import com.fraud.rulemanagement.dto.request.SubmitRuleRequest;
import com.fraud.rulemanagement.dto.request.UpdateRuleRequest;
import com.fraud.rulemanagement.dto.response.AuditLogResponse;
import com.fraud.rulemanagement.dto.response.RuleResponse;
import com.fraud.rulemanagement.entity.Rule;
import com.fraud.rulemanagement.entity.RuleAuditLog;
import com.fraud.rulemanagement.enums.AuditAction;
import com.fraud.rulemanagement.enums.RuleStatus;
import com.fraud.rulemanagement.exception.InvalidStatusTransitionException;
import com.fraud.rulemanagement.exception.MakerCheckerViolationException;
import com.fraud.rulemanagement.exception.RuleNotFoundException;
import com.fraud.rulemanagement.repository.RuleAuditLogRepository;
import com.fraud.rulemanagement.repository.RuleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class RuleLifecycleService {

    private final RuleRepository ruleRepository;
    private final RuleAuditLogRepository auditLogRepository;
    private final DrlConverterService drlConverterService;

    @Transactional
    public RuleResponse createDraftRule(CreateRuleRequest request) {
        drlConverterService.validateJson(request.getRuleJson());

        Rule rule = Rule.builder()
            .id(UUID.randomUUID().toString())
            .ruleName(request.getRuleName())
            .description(request.getDescription())
            .ruleJson(request.getRuleJson())
            .status(RuleStatus.DRAFT)
            .priority(request.getPriority() == null ? 100 : request.getPriority())
            .enabled(request.getEnabled() == null ? Boolean.TRUE : request.getEnabled())
            .createdBy(request.getCreatedBy())
            .createdAt(LocalDateTime.now())
            .build();

        ruleRepository.save(rule);
        logAudit(rule.getId(), AuditAction.CREATED, request.getCreatedBy(), null, RuleStatus.DRAFT, "Rule created as draft");

        log.info("Created draft rule {} by {}", rule.getRuleName(), rule.getCreatedBy());
        return toRuleResponse(rule);
    }

    @Transactional(readOnly = true)
    public List<RuleResponse> getAllRules(RuleStatus status) {
        List<Rule> rules = status == null
            ? ruleRepository.findAllByOrderByCreatedAtDesc()
            : ruleRepository.findByStatusOrderByCreatedAtDesc(status);
        return rules.stream().map(this::toRuleResponse).toList();
    }

    @Transactional(readOnly = true)
    public RuleResponse getRuleById(String id) {
        return toRuleResponse(getRuleOrThrow(id));
    }

    @Transactional
    public RuleResponse updateRule(String id, UpdateRuleRequest request) {
        Rule rule = getRuleOrThrow(id);
        RuleStatus oldStatus = rule.getStatus();

        if (rule.getStatus() != RuleStatus.DRAFT && rule.getStatus() != RuleStatus.REJECTED) {
            throw new InvalidStatusTransitionException("Only DRAFT or REJECTED rules can be updated");
        }

        if (request.getRuleJson() != null) {
            drlConverterService.validateJson(request.getRuleJson());
            rule.setRuleJson(request.getRuleJson());
            rule.setDrlContent(null);
        }
        if (request.getDescription() != null) {
            rule.setDescription(request.getDescription());
        }
        if (request.getPriority() != null) {
            rule.setPriority(request.getPriority());
        }
        if (request.getEnabled() != null) {
            rule.setEnabled(request.getEnabled());
        }

        rule.setUpdatedBy(request.getUpdatedBy());
        rule.setUpdatedAt(LocalDateTime.now());
        rule.setRejectedBy(null);
        rule.setRejectedAt(null);
        rule.setRejectionReason(null);

        ruleRepository.save(rule);
        logAudit(rule.getId(), AuditAction.UPDATED, request.getUpdatedBy(), oldStatus, rule.getStatus(), "Rule updated");

        log.info("Updated rule {} by {}", rule.getRuleName(), request.getUpdatedBy());
        return toRuleResponse(rule);
    }

    @Transactional
    public RuleResponse submitForApproval(String id, SubmitRuleRequest request) {
        Rule rule = getRuleOrThrow(id);
        RuleStatus oldStatus = rule.getStatus();

        if (oldStatus != RuleStatus.DRAFT && oldStatus != RuleStatus.REJECTED) {
            throw new InvalidStatusTransitionException("Only DRAFT or REJECTED rules can be submitted for approval");
        }

        rule.setDrlContent(drlConverterService.convertRuleJsonToDrl(rule));
        rule.setStatus(RuleStatus.PENDING_APPROVAL);
        rule.setSubmittedAt(LocalDateTime.now());
        rule.setUpdatedBy(request.getSubmittedBy());
        rule.setUpdatedAt(LocalDateTime.now());
        rule.setRejectedBy(null);
        rule.setRejectedAt(null);
        rule.setRejectionReason(null);

        ruleRepository.save(rule);
        logAudit(rule.getId(), AuditAction.SUBMITTED_FOR_APPROVAL, request.getSubmittedBy(), oldStatus, RuleStatus.PENDING_APPROVAL, null);

        log.info("Submitted rule {} for approval by {}", rule.getRuleName(), request.getSubmittedBy());
        return toRuleResponse(rule);
    }

    @Transactional
    public RuleResponse approveRule(String id, ApproveRuleRequest request) {
        Rule rule = getRuleOrThrow(id);
        RuleStatus oldStatus = rule.getStatus();

        if (oldStatus != RuleStatus.PENDING_APPROVAL) {
            throw new InvalidStatusTransitionException("Only PENDING_APPROVAL rules can be approved");
        }

        if (rule.getCreatedBy().equalsIgnoreCase(request.getApprovedBy())) {
            throw new MakerCheckerViolationException("Cannot approve own rule. Maker and Checker must be different.");
        }

        rule.setStatus(RuleStatus.APPROVED);
        rule.setApprovedBy(request.getApprovedBy());
        rule.setApprovedAt(LocalDateTime.now());
        rule.setUpdatedBy(request.getApprovedBy());
        rule.setUpdatedAt(LocalDateTime.now());

        ruleRepository.save(rule);
        logAudit(rule.getId(), AuditAction.APPROVED, request.getApprovedBy(), oldStatus, RuleStatus.APPROVED, request.getComments());

        log.info("Approved rule {} by {}", rule.getRuleName(), request.getApprovedBy());
        return toRuleResponse(rule);
    }

    @Transactional
    public RuleResponse rejectRule(String id, RejectRuleRequest request) {
        Rule rule = getRuleOrThrow(id);
        RuleStatus oldStatus = rule.getStatus();

        if (oldStatus != RuleStatus.PENDING_APPROVAL) {
            throw new InvalidStatusTransitionException("Only PENDING_APPROVAL rules can be rejected");
        }

        rule.setStatus(RuleStatus.REJECTED);
        rule.setRejectedBy(request.getRejectedBy());
        rule.setRejectedAt(LocalDateTime.now());
        rule.setRejectionReason(request.getRejectionReason());
        rule.setUpdatedBy(request.getRejectedBy());
        rule.setUpdatedAt(LocalDateTime.now());

        ruleRepository.save(rule);
        logAudit(rule.getId(), AuditAction.REJECTED, request.getRejectedBy(), oldStatus, RuleStatus.REJECTED, request.getRejectionReason());

        log.info("Rejected rule {} by {}", rule.getRuleName(), request.getRejectedBy());
        return toRuleResponse(rule);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getRuleAudit(String ruleId) {
        getRuleOrThrow(ruleId);
        return auditLogRepository.findByRuleIdOrderByPerformedAtDesc(ruleId)
            .stream()
            .map(this::toAuditResponse)
            .toList();
    }

    private Rule getRuleOrThrow(String id) {
        return ruleRepository.findById(id)
            .orElseThrow(() -> new RuleNotFoundException("Rule not found with id: " + id));
    }

    public RuleResponse toRuleResponse(Rule rule) {
        return RuleResponse.builder()
            .id(rule.getId())
            .ruleName(rule.getRuleName())
            .description(rule.getDescription())
            .ruleJson(rule.getRuleJson())
            .drlContent(rule.getDrlContent())
            .status(rule.getStatus())
            .priority(rule.getPriority())
            .enabled(rule.getEnabled())
            .createdBy(rule.getCreatedBy())
            .createdAt(rule.getCreatedAt())
            .updatedBy(rule.getUpdatedBy())
            .updatedAt(rule.getUpdatedAt())
            .submittedAt(rule.getSubmittedAt())
            .approvedBy(rule.getApprovedBy())
            .approvedAt(rule.getApprovedAt())
            .rejectedBy(rule.getRejectedBy())
            .rejectedAt(rule.getRejectedAt())
            .rejectionReason(rule.getRejectionReason())
            .deployedAt(rule.getDeployedAt())
            .deployedBy(rule.getDeployedBy())
            .build();
    }

    private AuditLogResponse toAuditResponse(RuleAuditLog audit) {
        return AuditLogResponse.builder()
            .id(audit.getId())
            .ruleId(audit.getRuleId())
            .action(audit.getAction())
            .performedBy(audit.getPerformedBy())
            .performedAt(audit.getPerformedAt())
            .oldStatus(audit.getOldStatus())
            .newStatus(audit.getNewStatus())
            .comments(audit.getComments())
            .build();
    }

    public void logAudit(String ruleId, AuditAction action, String performedBy, RuleStatus oldStatus, RuleStatus newStatus, String comments) {
        RuleAuditLog audit = RuleAuditLog.builder()
            .ruleId(ruleId)
            .action(action)
            .performedBy(performedBy)
            .performedAt(LocalDateTime.now())
            .oldStatus(oldStatus)
            .newStatus(newStatus)
            .comments(comments)
            .build();
        auditLogRepository.save(audit);
    }
}
