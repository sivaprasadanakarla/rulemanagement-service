package com.fraud.rulemanagement.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class DeployRulesRequest {

    @NotEmpty(message = "ruleIds must not be empty")
    private List<String> ruleIds;

    @NotBlank(message = "deployedBy is required")
    @Email(message = "deployedBy must be a valid email")
    private String deployedBy;
}
