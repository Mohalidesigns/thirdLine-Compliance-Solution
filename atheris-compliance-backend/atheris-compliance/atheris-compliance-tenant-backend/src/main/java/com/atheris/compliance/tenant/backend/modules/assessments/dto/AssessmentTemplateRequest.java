package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class AssessmentTemplateRequest {
    private String code;
    private String name;
    private String category;
    private String framework;
    private String appliesTo;
    private String versionNote;
    private String description;
    private Integer ownerUserId;
    private String ownerName;
    private Map<String, Object> scoring;
    private List<TemplateQuestionRequest> questions;
    private List<Long> obligationIds;
}
