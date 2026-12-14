package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class TemplateQuestionRequest {
    private Long questionId;
    private String section;
    private Integer ordinal;
    private Integer weightOverride;
    private Boolean mandatoryOverride;
    private Boolean evidenceOverride;
}
