package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class SaveResponsesRequest {
    private List<ResponseItem> responses;

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ResponseItem {
        private Long questionId;
        private String responseValue;
        private String comment;
        private Boolean notApplicable;
        private String naJustification;
    }
}
