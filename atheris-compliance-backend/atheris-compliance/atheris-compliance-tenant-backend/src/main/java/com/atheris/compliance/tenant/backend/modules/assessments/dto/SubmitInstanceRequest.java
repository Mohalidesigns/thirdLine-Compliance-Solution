package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class SubmitInstanceRequest {
    private Boolean attest;
    private String attestationStatement;
}
