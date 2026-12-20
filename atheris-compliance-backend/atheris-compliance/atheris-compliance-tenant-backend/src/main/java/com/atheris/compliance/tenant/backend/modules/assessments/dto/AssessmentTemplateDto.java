package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentTemplateDto {
    private Long templateId;
    private String code;
    private String name;
    private String category;
    private String framework;
    private String appliesTo;
    private String versionNote;
    private String description;
    private Integer version;
    private Integer approvedVersion;
    private Boolean pendingApproval;
    private Boolean adopted;
    private Integer ownerUserId;
    private String ownerName;
    private Map<String, Object> scoring;
    private Map<String, Object> approvals;
    private Long questionCount;
    private Instant createdAt;
    private Instant updatedAt;
    private List<TemplateQuestionDto> questions;
    private List<ObligationRef> obligations;

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ObligationRef {
        private Long obligationId;
        private String title;
        private String actName;
        private Integer obligationNumber;
        private String sectionReference;
    }
}
