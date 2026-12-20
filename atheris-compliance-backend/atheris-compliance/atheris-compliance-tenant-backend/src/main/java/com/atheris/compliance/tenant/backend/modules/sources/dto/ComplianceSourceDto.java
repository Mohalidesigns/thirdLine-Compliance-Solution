package com.atheris.compliance.tenant.backend.modules.sources.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

import java.util.List;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ComplianceSourceDto {
    private Long sourceId;
    private String kind;
    private String code;
    private String name;
    private String description;
    private String issuer;
    private String jurisdiction;
    private String versionLabel;
    private String sourceUrl;
    private Long regulationId;
    private Boolean isInternal;
    private String status;
    private long obligationCount;
    private long controlCount;
    @Builder.Default private List<ObligationRef> obligations = List.of();
    @Builder.Default private List<ControlRef> directControls = List.of();
    @Builder.Default private List<ControlRef> obligationControls = List.of();

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ObligationRef {
        private Long obligationId;
        private String title;
        private String sectionReference;
        private Integer obligationNumber;
        private String complianceState;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ControlRef {
        private Integer controlId;
        private String controlNumber;
        private String name;
        private String status;
    }
}
