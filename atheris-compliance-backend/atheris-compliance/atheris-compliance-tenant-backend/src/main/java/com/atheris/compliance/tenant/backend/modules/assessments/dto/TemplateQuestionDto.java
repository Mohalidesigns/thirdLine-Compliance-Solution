package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class TemplateQuestionDto {
    private Long questionId;
    private String code;
    private String text;
    private Integer themeId;
    private String themeName;
    private String responseType;
    private String criticality;
    private String evidenceToAttach;
    private String section;
    private Integer ordinal;
    private Integer weight;
    private Boolean isMandatory;
    private Boolean evidenceRequired;
}
