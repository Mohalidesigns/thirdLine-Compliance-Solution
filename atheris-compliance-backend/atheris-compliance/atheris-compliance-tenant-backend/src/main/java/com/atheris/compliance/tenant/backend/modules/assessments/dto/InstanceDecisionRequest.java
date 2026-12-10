package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class InstanceDecisionRequest {
    private String decision;
    private String notes;
    private List<ResponseReview> responses;

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ResponseReview {
        private Long responseId;
        private String decision;
        private String comment;
    }
}
