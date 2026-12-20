package com.atheris.compliance.tenant.backend.modules.sources.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data @Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class ComplianceSourceStatsDto {
    private long total;
    private Map<String, Long> byKind;
    private List<String> kinds;
}
