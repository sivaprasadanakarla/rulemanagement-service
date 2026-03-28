package com.fraud.rulemanagement.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateRuleRequest {

    @Size(max = 500, message = "description cannot exceed 500 characters")
    private String description;

    private String ruleJson;

    @NotBlank(message = "updatedBy is required")
    @Email(message = "updatedBy must be a valid email")
    private String updatedBy;

    @Min(value = 1, message = "priority must be between 1 and 1000")
    @Max(value = 1000, message = "priority must be between 1 and 1000")
    private Integer priority;

    private Boolean enabled;
}
