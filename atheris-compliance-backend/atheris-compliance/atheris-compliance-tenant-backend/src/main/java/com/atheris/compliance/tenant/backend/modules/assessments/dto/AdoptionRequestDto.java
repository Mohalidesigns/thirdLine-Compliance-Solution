package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.time.Instant;
import java.util.Map;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AdoptionRequestDto {
    private Long requestId;
    private Long templateId;
    private String templateName;
    private String templateCategory;
    private Integer templateVersion;
    private Long adoptedTemplateId;
    private String purpose;
    private Map<String, Object> configuration;
    private Integer requestedByUserId;
    private String requestedByName;
    private String status;
    private String decision;
    private String decisionNotes;
    private Integer decidedByUserId;
    private String decidedByName;
    private Instant decidedAt;
    private Integer cycle;
    private Long questionCount;
    private Instant createdAt;
}
