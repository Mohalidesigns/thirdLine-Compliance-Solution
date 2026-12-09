package com.atheris.compliance.tenant.backend.modules.assessments.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "assessment_template_questions")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentTemplateQuestion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long templateId;

    @Column(nullable = false)
    private Long questionId;

    private String section;

    @Builder.Default
    private Integer ordinal = 0;

    private Integer weightOverride;
    private Boolean mandatoryOverride;
    private Boolean evidenceOverride;
}
