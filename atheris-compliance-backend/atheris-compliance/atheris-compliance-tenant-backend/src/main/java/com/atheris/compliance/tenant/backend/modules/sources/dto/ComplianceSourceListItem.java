package com.atheris.compliance.tenant.backend.modules.sources.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Builder;
import lombok.Data;

@Data @Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class ComplianceSourceListItem {
    private Long sourceId;
    private String kind;
    private String code;
    private String name;
    private String issuer;
    private String jurisdiction;
    private String versionLabel;
    private Boolean isInternal;
    private String status;
    private String theme;
    private long obligationCount;
    private long controlCount;
}
