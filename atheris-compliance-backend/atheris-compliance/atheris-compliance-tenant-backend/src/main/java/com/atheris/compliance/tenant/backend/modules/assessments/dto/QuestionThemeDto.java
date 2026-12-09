package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class QuestionThemeDto {
    private Integer themeId;
    private String name;
    private String description;
    private Boolean isActive;
    private Long usedBy;
}
