package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class AssessmentQuestionRequest {
    private String code;
    private String text;
    private String guidance;
    private Integer themeId;
    private String responseType;
    private List<String> options;
    private Boolean isMandatory;
    private Boolean evidenceRequired;
    private Boolean commentRequired;
    private Integer weight;
    private Long linkedObligationId;
    private Integer linkedControlId;
    private String status;
}
