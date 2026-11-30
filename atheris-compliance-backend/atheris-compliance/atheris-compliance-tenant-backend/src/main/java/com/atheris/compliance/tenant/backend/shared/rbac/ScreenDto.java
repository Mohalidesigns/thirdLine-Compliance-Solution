package com.atheris.compliance.tenant.backend.shared.rbac;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScreenDto {
    private String resource;
    private String label;
    private String group;
    private String route;
}
