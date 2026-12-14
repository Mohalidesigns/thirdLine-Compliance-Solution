package com.atheris.compliance.tenant.backend.modules.assessments.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "assessment_instances")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentInstance {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long instanceId;

    @Column(nullable = false)
    private Long campaignId;

    @Column(nullable = false)
    private Long templateId;

    @Builder.Default
    private Integer templateVersion = 1;

    private String reference;
    private Integer respondentUserId;
    private Integer attestorUserId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> scoringSnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> settingsSnapshot;

    @Column(columnDefinition = "text")
    private String respondentName;

    private Integer departmentId;

    @Column(columnDefinition = "text")
    private String departmentName;

    private Integer teamId;

    @Builder.Default
    private String status = "PENDING";

    private BigDecimal score;
    private String complianceStatus;
    private BigDecimal completionPct;

    private Instant submittedAt;

    @Column(columnDefinition = "text")
    private String submittedByName;

    @Builder.Default
    private Boolean attested = false;

    @Column(columnDefinition = "text")
    private String attestedByName;

    private Instant attestedAt;

    @Column(columnDefinition = "text")
    private String attestationStatement;

    private Instant reviewedAt;
    private Integer reviewedByUserId;

    @Column(columnDefinition = "text")
    private String reviewedByName;

    private String reviewDecision;

    @Column(columnDefinition = "text")
    private String reviewNotes;

    private Instant closedAt;

    private Instant createdAt;
    private Instant updatedAt;

    @PrePersist void onCreate() { createdAt = updatedAt = Instant.now(); }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
