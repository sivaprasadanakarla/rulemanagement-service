package com.fraud.rulemanagement.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RejectRuleRequest {

    @NotBlank(message = "rejectedBy is required")
    @Email(message = "rejectedBy must be a valid email")
    private String rejectedBy;

    @NotBlank(message = "rejectionReason is required")
    @Size(min = 10, message = "rejectionReason must be at least 10 characters")
    private String rejectionReason;
}
