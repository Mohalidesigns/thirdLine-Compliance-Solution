package com.atheris.compliance.tenant.backend.modules.users.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScreenAccessDto {
    private String resource;
    private String access;
}
