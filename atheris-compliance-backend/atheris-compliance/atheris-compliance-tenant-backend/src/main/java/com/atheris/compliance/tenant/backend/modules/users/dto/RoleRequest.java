package com.atheris.compliance.tenant.backend.modules.users.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class RoleRequest {
    private String name;
    private String description;
    private String scope;
    private List<ScreenAccessDto> permissions;
}
