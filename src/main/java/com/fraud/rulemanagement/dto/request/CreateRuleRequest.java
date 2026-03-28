package com.fraud.rulemanagement.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateRuleRequest {

    @NotBlank(message = "ruleName is required")
    @Size(min = 3, max = 100, message = "ruleName must be between 3 and 100 characters")
    @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "ruleName must contain only alphanumeric characters and underscores")
    private String ruleName;

    @Size(max = 500, message = "description cannot exceed 500 characters")
    private String description;

    @NotBlank(message = "ruleJson is required")
    private String ruleJson;

    @NotBlank(message = "createdBy is required")
    @Email(message = "createdBy must be a valid email")
    private String createdBy;

    @Min(value = 1, message = "priority must be between 1 and 1000")
    @Max(value = 1000, message = "priority must be between 1 and 1000")
    private Integer priority = 100;

    private Boolean enabled = true;
}
