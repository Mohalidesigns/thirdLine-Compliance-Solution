package com.atheris.compliance.tenant.backend.modules.assessments.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.TemplateQuestionRequest;
import java.util.List;

@Entity
@Table(name = "assessment_adoption_requests")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentAdoptionRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long requestId;

    @Column(nullable = false)
    private Long templateId;

    @Builder.Default
    private Integer templateVersion = 1;

    private Long adoptedTemplateId;

    private Long submittedAdoptedTemplateId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<TemplateQuestionRequest> submittedQuestions;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> submittedScoring;

    @Column(columnDefinition = "text")
    private String purpose;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> configuration;

    private Integer requestedByUserId;

    @Column(columnDefinition = "text")
    private String requestedByName;

    @Builder.Default
    private String status = "PENDING_CCO_APPROVAL";

    private String decision;

    @Column(columnDefinition = "text")
    private String decisionNotes;

    private Integer decidedByUserId;

    @Column(columnDefinition = "text")
    private String decidedByName;

    private Instant decidedAt;

    @Builder.Default
    private Integer cycle = 1;

    private Instant createdAt;
    private Instant updatedAt;

    @PrePersist void onCreate() { createdAt = updatedAt = Instant.now(); }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
