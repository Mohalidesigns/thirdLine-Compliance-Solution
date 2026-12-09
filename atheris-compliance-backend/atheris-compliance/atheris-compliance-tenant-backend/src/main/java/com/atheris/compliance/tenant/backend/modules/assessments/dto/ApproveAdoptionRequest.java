package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class ApproveAdoptionRequest {
    private String decision;
    private String notes;
}
