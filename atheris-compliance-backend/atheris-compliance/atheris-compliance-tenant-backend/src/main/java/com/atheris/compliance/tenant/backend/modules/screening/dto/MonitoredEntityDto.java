package com.atheris.compliance.tenant.backend.modules.screening.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class MonitoredEntityDto {
    private Long entityId;
    private String entityType;
    private String name;
    private List<String> aliases;
    private String country;
    private String birthDate;
    private String registrationNo;
    private Integer stakeholderId;
    private String notes;
    private String status;
    private Instant lastScreenedAt;
    private Instant createdAt;
    @Builder.Default
    private List<ResultItem> results = List.of();

    @Data
    @Builder
    public static class ResultItem {
        private String datasetCode;
        private String datasetLabel;
        private String matchedName;
        private String schemaType;
    }
}
