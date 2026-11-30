package com.atheris.compliance.tenant.backend.modules.users.dto;

import lombok.Builder;
import lombok.Data;
import java.util.Map;

@Data
@Builder
public class RoleDto {
    private Integer roleId;
    private String code;
    private String name;
    private String description;
    private String scope;
    private Boolean isSystem;
    @Builder.Default
    private Map<String, String> permissions = Map.of();
}
