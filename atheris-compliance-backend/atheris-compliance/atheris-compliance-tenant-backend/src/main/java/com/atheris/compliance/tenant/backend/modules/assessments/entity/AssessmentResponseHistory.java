package com.atheris.compliance.tenant.backend.modules.assessments.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "assessment_response_history")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentResponseHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long historyId;

    @Column(nullable = false)
    private Long responseId;

    @Column(columnDefinition = "text")
    private String responseValue;

    @Column(columnDefinition = "text")
    private String comment;

    @Builder.Default
    private Boolean notApplicable = false;

    @Column(columnDefinition = "text")
    private String naJustification;

    @Column(columnDefinition = "text")
    private String reviewerComment;

    private String validationStatus;

    private Integer changedByUserId;

    @Column(columnDefinition = "text")
    private String changedByName;

    @Builder.Default
    private Instant changedAt = Instant.now();
}
