package com.fraud.rulemanagement.controller;

import com.fraud.rulemanagement.dto.request.DeployRulesRequest;
import com.fraud.rulemanagement.dto.response.DeploymentResponse;
import com.fraud.rulemanagement.service.DeploymentService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/deployments")
@RequiredArgsConstructor
@Tag(name = "Deployment Management", description = "Endpoints for approved rule deployments and deployment history")
public class DeploymentController {

    private final DeploymentService deploymentService;

    @PostMapping
    @Operation(summary = "Deploy approved rules", description = "Deploys one or more APPROVED rules and commits DRL files to git")
    public ResponseEntity<DeploymentResponse> deployRules(@Valid @RequestBody DeployRulesRequest request) {
        DeploymentResponse response = deploymentService.deployApprovedRules(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "Get deployment history", description = "Returns deployment history ordered by deployed_at desc")
    public ResponseEntity<List<DeploymentResponse>> getDeploymentHistory(@RequestParam(required = false) Integer limit) {
        return ResponseEntity.ok(deploymentService.getDeploymentHistory(limit));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get deployment by id", description = "Returns deployment details and linked rules")
    public ResponseEntity<DeploymentResponse> getDeploymentById(@Parameter(description = "Deployment id") @PathVariable Long id) {
        return ResponseEntity.ok(deploymentService.getDeploymentById(id));
    }
}
