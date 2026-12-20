package com.atheris.compliance.tenant.backend.modules.assessments.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "assessment_instance_obligations")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentInstanceObligation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long instanceId;

    @Column(nullable = false)
    private Long obligationId;

    private String rating;

    private Instant createdAt;

    @PrePersist void onCreate() { createdAt = Instant.now(); }
}
