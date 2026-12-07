package com.atheris.compliance.tenant.backend.modules.screening.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

@Data
public class MonitoredEntityRequest {
    private String entityType;
    @NotBlank
    private String name;
    private List<String> aliases;
    private String country;
    private String birthDate;
    private String registrationNo;
    private Integer stakeholderId;
    private String notes;
    private String status;
}
