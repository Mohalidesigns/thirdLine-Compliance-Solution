package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentCampaignDto {
    private Long campaignId;
    private String reference;
    private String name;
    private String description;
    private String purpose;
    private String assessmentType;
    private String framework;
    private String assessmentPeriod;
    private Long templateId;
    private String templateName;
    private Integer templateVersion;
    private Map<String, Object> scope;
    private Map<String, Object> respondents;
    private Map<String, Object> settings;
    private Map<String, Object> scoring;
    private LocalDate plannedStartDate;
    private LocalDate responseDeadline;
    private LocalDate reviewDeadline;
    private LocalDate attestationDeadline;
    private String status;
    private String decision;
    private String decisionNotes;
    private Integer decidedByUserId;
    private String decidedByName;
    private Instant decidedAt;
    private Instant launchedAt;
    private Integer createdByUserId;
    private String createdByName;
    private Long instanceCount;
    private Instant createdAt;
    private Instant updatedAt;
}
