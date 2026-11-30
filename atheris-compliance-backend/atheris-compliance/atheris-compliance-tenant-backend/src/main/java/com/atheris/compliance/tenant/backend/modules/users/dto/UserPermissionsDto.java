package com.atheris.compliance.tenant.backend.modules.users.dto;

import com.atheris.compliance.tenant.backend.shared.rbac.ScreenDto;
import lombok.Builder;
import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class UserPermissionsDto {
    private Integer userId;
    private String role;
    private String scope;
    @Builder.Default
    private Map<String, String> defaults = Map.of();
    @Builder.Default
    private Map<String, String> effective = Map.of();
    @Builder.Default
    private List<ScreenDto> catalog = List.of();
}
