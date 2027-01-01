package com.atheris.compliance.tenant.backend.modules.sources.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ComplianceSourceRequest {
    private String kind;
    private String code;
    private String name;
    private String description;
    private String theme;
    private String issuer;
    private String jurisdiction;
    private String versionLabel;
    private String sourceUrl;
    private String status;
    private List<Integer> controlIds;
}
