package com.atheris.compliance.tenant.backend.modules.assessments.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "assessment_attestations")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentAttestation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long attestationId;

    @Column(nullable = false)
    private Long instanceId;

    private Integer assessmentVersion;
    private Integer attestedByUserId;

    @Column(columnDefinition = "text")
    private String attestedByName;

    @Column(columnDefinition = "text")
    private String roleDesignation;

    @Column(columnDefinition = "text", nullable = false)
    private String statement;

    @Builder.Default
    private Integer statementVersion = 1;

    @Builder.Default
    private String status = "CONFIRMED";

    @Builder.Default
    private Instant confirmedAt = Instant.now();
}
