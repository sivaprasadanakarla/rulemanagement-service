package com.fraud.rulemanagement.controller;

import com.fraud.rulemanagement.dto.request.ApproveRuleRequest;
import com.fraud.rulemanagement.dto.request.CreateRuleRequest;
import com.fraud.rulemanagement.dto.request.RejectRuleRequest;
import com.fraud.rulemanagement.dto.request.SubmitRuleRequest;
import com.fraud.rulemanagement.dto.request.UpdateRuleRequest;
import com.fraud.rulemanagement.dto.response.AuditLogResponse;
import com.fraud.rulemanagement.dto.response.RuleResponse;
import com.fraud.rulemanagement.enums.RuleStatus;
import com.fraud.rulemanagement.service.RuleLifecycleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/rules")
@RequiredArgsConstructor
@Tag(name = "Rule Management", description = "Endpoints for rule creation, lifecycle actions, and audit tracking")
public class RuleController {

    private final RuleLifecycleService ruleLifecycleService;

    @PostMapping
    @Operation(summary = "Create draft rule", description = "Creates a rule in DRAFT status without DRL conversion")
    public ResponseEntity<RuleResponse> createRule(@Valid @RequestBody CreateRuleRequest request) {
        RuleResponse response = ruleLifecycleService.createDraftRule(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "Get all rules", description = "Returns all rules, optionally filtered by status")
    public ResponseEntity<List<RuleResponse>> getAllRules(@RequestParam(required = false) RuleStatus status) {
        return ResponseEntity.ok(ruleLifecycleService.getAllRules(status));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get rule by id", description = "Returns full rule details by rule id")
    public ResponseEntity<RuleResponse> getRuleById(@Parameter(description = "Rule UUID") @PathVariable String id) {
        return ResponseEntity.ok(ruleLifecycleService.getRuleById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update draft/rejected rule", description = "Updates rule fields only when status is DRAFT or REJECTED")
    public ResponseEntity<RuleResponse> updateRule(@Parameter(description = "Rule UUID") @PathVariable String id, @Valid @RequestBody UpdateRuleRequest request) {
        return ResponseEntity.ok(ruleLifecycleService.updateRule(id, request));
    }

    @PutMapping("/{id}/submit")
    @Operation(summary = "Submit for approval", description = "Converts rule JSON to DRL and moves status to PENDING_APPROVAL")
    public ResponseEntity<RuleResponse> submitRule(@Parameter(description = "Rule UUID") @PathVariable String id, @Valid @RequestBody SubmitRuleRequest request) {
        return ResponseEntity.ok(ruleLifecycleService.submitForApproval(id, request));
    }

    @PutMapping("/{id}/approve")
    @Operation(summary = "Approve rule", description = "Approves a pending rule with maker-checker validation")
    public ResponseEntity<RuleResponse> approveRule(@Parameter(description = "Rule UUID") @PathVariable String id, @Valid @RequestBody ApproveRuleRequest request) {
        return ResponseEntity.ok(ruleLifecycleService.approveRule(id, request));
    }

    @PutMapping("/{id}/reject")
    @Operation(summary = "Reject rule", description = "Rejects a pending rule and stores rejection reason")
    public ResponseEntity<RuleResponse> rejectRule(@Parameter(description = "Rule UUID") @PathVariable String id, @Valid @RequestBody RejectRuleRequest request) {
        return ResponseEntity.ok(ruleLifecycleService.rejectRule(id, request));
    }

    @GetMapping("/{id}/audit")
    @Operation(summary = "Get rule audit log", description = "Returns status transition and audit history for a rule")
    public ResponseEntity<List<AuditLogResponse>> getAudit(@Parameter(description = "Rule UUID") @PathVariable String id) {
        return ResponseEntity.ok(ruleLifecycleService.getRuleAudit(id));
    }
}
