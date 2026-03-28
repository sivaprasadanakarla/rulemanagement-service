package com.fraud.rulemanagement.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ApproveRuleRequest {

    @NotBlank(message = "approvedBy is required")
    @Email(message = "approvedBy must be a valid email")
    private String approvedBy;

    @Size(max = 1000, message = "comments cannot exceed 1000 characters")
    private String comments;
}
