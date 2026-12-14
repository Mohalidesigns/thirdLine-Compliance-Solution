package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentInstanceDto {
    private Long instanceId;
    private Long campaignId;
    private String campaignName;
    private Long templateId;
    private String templateName;
    private Integer templateVersion;
    private String reference;
    private Integer respondentUserId;
    private String respondentName;
    private Integer attestorUserId;
    private Map<String, Object> settingsSnapshot;
    private Integer departmentId;
    private String departmentName;
    private Integer teamId;
    private String status;
    private BigDecimal score;
    private String complianceStatus;
    private BigDecimal completionPct;
    private Instant submittedAt;
    private String submittedByName;
    private Boolean attested;
    private String attestedByName;
    private Instant attestedAt;
    private String attestationStatement;
    private Instant reviewedAt;
    private Integer reviewedByUserId;
    private String reviewedByName;
    private String reviewDecision;
    private String reviewNotes;
    private Instant closedAt;
    private Long totalQuestions;
    private Long answeredQuestions;
    private Instant createdAt;
    private Instant updatedAt;
    private List<AssessmentResponseDto> responses;
}
