package com.atheris.compliance.tenant.backend.modules.assessments.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "assessment_approvals")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentApproval {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long approvalId;

    @Column(nullable = false)
    private String subjectType;

    @Column(nullable = false)
    private Long subjectId;

    private String stage;
    private Integer versionReviewed;
    private Long relatedEntityId;
    private String decision;

    @Column(columnDefinition = "text")
    private String comments;

    private String previousState;
    private String nextState;
    private Integer decidedByUserId;

    @Column(columnDefinition = "text")
    private String decidedByName;

    @Builder.Default
    private Instant decidedAt = Instant.now();

    @PrePersist void onCreate() { if (decidedAt == null) decidedAt = Instant.now(); }
}
