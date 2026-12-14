package com.atheris.compliance.tenant.backend.modules.assessments.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

@Entity
@Table(name = "assessment_campaigns")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentCampaign {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long campaignId;

    private String reference;

    @Column(columnDefinition = "text", nullable = false)
    private String name;

    @Column(columnDefinition = "text")
    private String description;

    private String purpose;
    private String assessmentType;
    private String framework;
    private String assessmentPeriod;

    @Column(nullable = false)
    private Long templateId;

    @Builder.Default
    private Integer templateVersion = 1;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> scope;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> respondents;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> settings;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> scoring;

    private LocalDate plannedStartDate;
    private LocalDate responseDeadline;
    private LocalDate reviewDeadline;
    private LocalDate attestationDeadline;

    @Builder.Default
    private String status = "DRAFT";

    private String decision;

    @Column(columnDefinition = "text")
    private String decisionNotes;

    private Integer decidedByUserId;

    @Column(columnDefinition = "text")
    private String decidedByName;

    private Instant decidedAt;
    private Instant launchedAt;
    private Integer createdByUserId;

    @Column(columnDefinition = "text")
    private String createdByName;

    private Instant createdAt;
    private Instant updatedAt;

    @PrePersist void onCreate() { createdAt = updatedAt = Instant.now(); }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
