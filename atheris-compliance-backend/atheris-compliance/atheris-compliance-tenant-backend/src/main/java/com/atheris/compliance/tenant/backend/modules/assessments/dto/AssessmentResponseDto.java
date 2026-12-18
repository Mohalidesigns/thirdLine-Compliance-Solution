package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.time.Instant;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentResponseDto {
    private Long responseId;
    private Long questionId;
    private Long obligationId;
    private Integer controlId;
    private String code;
    private String questionText;
    private String themeName;
    private String responseType;
    private java.util.List<String> options;
    private String criticality;
    private String evidenceToAttach;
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
    private Boolean gapConverted;
    private Instant respondedAt;
    private java.util.List<ResponseHistoryItem> history;

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ResponseHistoryItem {
        private String responseValue;
        private String comment;
        private String reviewerComment;
        private String validationStatus;
        private String changedByName;
        private Instant changedAt;
    }
}
