package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.util.Map;
import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class AdoptionRequestRequest {
    private Long templateId;
    private String purpose;
    private Map<String, Object> configuration;
    private Long adoptedTemplateId;
    private List<TemplateQuestionRequest> questions;
    private Map<String, Object> scoring;
}
