package com.atheris.compliance.tenant.backend.modules.assessments.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "assessment_questions")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentQuestion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long questionId;

    private String code;

    @Column(columnDefinition = "text", nullable = false)
    private String text;

    private Integer themeId;

    @Builder.Default
    private String responseType = "YES_NO_PARTIAL";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> options;

    @Builder.Default
    private String criticality = "Standard";

    @Column(columnDefinition = "text")
    private String evidenceToAttach;

    @Builder.Default
    private Boolean isMandatory = true;

    @Builder.Default
    private Boolean evidenceRequired = false;

    @Builder.Default
    private Boolean commentRequired = false;

    @Builder.Default
    private Integer weight = 1;

    private Long linkedObligationId;
    private Integer linkedControlId;

    @Builder.Default
    private String status = "Active";

    @Builder.Default
    private Integer version = 1;

    private Integer createdByUserId;

    private Instant createdAt;
    private Instant updatedAt;

    @PrePersist void onCreate() { createdAt = updatedAt = Instant.now(); }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
