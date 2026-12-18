package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.util.List;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentQuestionDto {
    private Long questionId;
    private String code;
    private String text;
    private Integer themeId;
    private String themeName;
    private String responseType;
    private List<String> options;
    private String criticality;
    private String evidenceToAttach;
    private Boolean isMandatory;
    private Boolean evidenceRequired;
    private Boolean commentRequired;
    private Integer weight;
    private Long linkedObligationId;
    private String linkedObligationTitle;
    private Integer linkedControlId;
    private String linkedControlName;
    private String status;
    private Integer version;
    private Long usedInTemplates;
}
