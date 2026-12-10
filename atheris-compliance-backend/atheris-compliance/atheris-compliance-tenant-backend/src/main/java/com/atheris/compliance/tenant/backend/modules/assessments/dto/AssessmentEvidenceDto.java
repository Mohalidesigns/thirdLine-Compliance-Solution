package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.time.Instant;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentEvidenceDto {
    private Long fileId;
    private Long instanceId;
    private String instanceReference;
    private Long responseId;
    private String sourceType;
    private String questionText;
    private String originalName;
    private String description;
    private String mimeType;
    private Long fileSize;
    private Integer uploadedByUserId;
    private Instant createdAt;
}
