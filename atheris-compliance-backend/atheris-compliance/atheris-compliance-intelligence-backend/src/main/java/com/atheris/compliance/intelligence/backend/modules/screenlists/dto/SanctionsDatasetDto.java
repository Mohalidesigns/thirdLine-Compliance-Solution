package com.atheris.compliance.intelligence.backend.modules.screenlists.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class SanctionsDatasetDto {
    private String code;
    private String label;
    private String country;
    private String authority;
    private String sourceUrl;
    private String latestVersion;
    private long entityCount;
    private Instant lastUpdatedAt;
    private List<String> availableVersions;
}
