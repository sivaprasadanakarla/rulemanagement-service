package com.fraud.rulemanagement.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SubmitRuleRequest {

    @NotBlank(message = "submittedBy is required")
    @Email(message = "submittedBy must be a valid email")
    private String submittedBy;
}
