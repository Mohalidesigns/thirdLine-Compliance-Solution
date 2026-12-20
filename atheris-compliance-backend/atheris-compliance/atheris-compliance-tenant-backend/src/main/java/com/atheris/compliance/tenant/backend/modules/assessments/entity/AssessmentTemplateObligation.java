package com.atheris.compliance.tenant.backend.modules.assessments.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "assessment_template_obligations")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentTemplateObligation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long templateId;

    @Column(nullable = false)
    private Long obligationId;

    private Instant createdAt;

    @PrePersist void onCreate() { createdAt = Instant.now(); }
}
