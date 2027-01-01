package com.atheris.compliance.tenant.backend.modules.assessments.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;

@Entity
@Table(name = "assessment_templates")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentTemplate {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long templateId;

    private String code;

    @Column(columnDefinition = "text", nullable = false)
    private String name;

    private String category;
    private String framework;

    @Column(columnDefinition = "text")
    private String appliesTo;

    @Column(columnDefinition = "text")
    private String versionNote;

    @Column(columnDefinition = "text")
    private String description;

    private Long sourceId;

    @Builder.Default
    private Integer version = 1;

    private Integer approvedVersion;

    @Builder.Default
    private Boolean adopted = false;

    private Integer ownerUserId;

    @Column(columnDefinition = "text")
    private String ownerName;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> scoring;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> approvals;

    private Integer createdByUserId;

    private Instant createdAt;
    private Instant updatedAt;

    @PrePersist void onCreate() { createdAt = updatedAt = Instant.now(); }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
