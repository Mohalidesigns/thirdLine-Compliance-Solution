package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class AttestationRequest {
    private String statement;
    private String roleDesignation;
}
