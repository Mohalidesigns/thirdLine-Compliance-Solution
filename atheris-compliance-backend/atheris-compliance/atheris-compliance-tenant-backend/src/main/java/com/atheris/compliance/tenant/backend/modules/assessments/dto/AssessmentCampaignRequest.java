package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.time.LocalDate;
import java.util.Map;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class AssessmentCampaignRequest {
    private String name;
    private String description;
    private String purpose;
    private String assessmentType;
    private String framework;
    private String assessmentPeriod;
    private Long templateId;
    private Map<String, Object> scope;
    private Map<String, Object> respondents;
    private Map<String, Object> settings;
    private Map<String, Object> scoring;
    private Map<String, Object> adoptionConfiguration;
    private LocalDate plannedStartDate;
    private LocalDate responseDeadline;
    private LocalDate reviewDeadline;
    private LocalDate attestationDeadline;
}
