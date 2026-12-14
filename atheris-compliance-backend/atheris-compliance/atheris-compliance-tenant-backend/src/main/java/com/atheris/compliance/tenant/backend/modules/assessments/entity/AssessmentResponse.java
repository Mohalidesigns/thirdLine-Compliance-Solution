package com.atheris.compliance.tenant.backend.modules.assessments.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "assessment_responses")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentResponse {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long responseId;

    @Column(nullable = false)
    private Long instanceId;

    @Column(nullable = false)
    private Long questionId;

    @Builder.Default
    private Integer questionVersion = 1;

    @Column(columnDefinition = "text")
    private String questionTextSnapshot;

    private String questionCodeSnapshot;
    private String responseTypeSnapshot;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> optionsSnapshot;

    private Boolean mandatorySnapshot;
    private Boolean evidenceRequiredSnapshot;
    private Long linkedObligationIdSnapshot;
    private Integer linkedControlIdSnapshot;

    private String section;

    @Builder.Default
    private Integer ordinal = 0;

    @Column(columnDefinition = "text")
    private String responseValue;

    @Column(columnDefinition = "text")
    private String comment;

    @Builder.Default
    private Boolean notApplicable = false;

    @Column(columnDefinition = "text")
    private String naJustification;

    @Builder.Default
    private String validationStatus = "PENDING";

    @Column(columnDefinition = "text")
    private String reviewerComment;

    @Builder.Default
    private Boolean gapConverted = false;

    private Long findingId;

    private Integer respondedByUserId;

    @Column(columnDefinition = "text")
    private String respondedByName;

    private Instant respondedAt;

    private Instant updatedAt;

    @PrePersist void onCreate() { updatedAt = Instant.now(); }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
