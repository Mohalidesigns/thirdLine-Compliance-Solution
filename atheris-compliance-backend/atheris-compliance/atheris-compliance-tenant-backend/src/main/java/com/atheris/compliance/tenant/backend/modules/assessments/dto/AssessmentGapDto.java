package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentGapDto {
    private Long responseId;
    private Long instanceId;
    private String instanceReference;
    private Long campaignId;
    private String campaignName;
    private Long questionId;
    private String questionText;
    private String responseValue;
    private Long obligationId;
    private Integer controlId;
    private Boolean convertedToFinding;
    private Long findingId;
    private String findingStatus;
}
