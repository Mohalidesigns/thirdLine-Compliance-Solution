package com.atheris.compliance.tenant.backend.modules.screening.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class ScreeningStatsDto {
    private long monitoredCount;
    private long listEntryCount;
    private List<DatasetState> datasets;

    @Data
    @Builder
    public static class DatasetState {
        private String datasetCode;
        private String label;
        private String localVersion;
        private Integer entryCount;
        private Instant lastSyncedAt;
    }
}
