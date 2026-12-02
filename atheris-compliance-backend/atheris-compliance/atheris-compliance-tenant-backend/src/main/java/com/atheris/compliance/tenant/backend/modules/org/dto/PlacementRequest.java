package com.atheris.compliance.tenant.backend.modules.org.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class PlacementRequest {
    @NotNull
    private Integer departmentId;
    private Integer teamId;
}
