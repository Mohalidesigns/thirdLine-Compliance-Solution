package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.time.Instant;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentResponseDto {
    private Long responseId;
    private Long questionId;
    private String code;
    private String questionText;
    private String themeName;
    private String responseType;
    private String section;
    private Integer ordinal;
    private Boolean isMandatory;
    private Boolean evidenceRequired;
    private String responseValue;
    private String comment;
    private Boolean notApplicable;
    private String naJustification;
    private String validationStatus;
    private String reviewerComment;
    private Instant respondedAt;
}
