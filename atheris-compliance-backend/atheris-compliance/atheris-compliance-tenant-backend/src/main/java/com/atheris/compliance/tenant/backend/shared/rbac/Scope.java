package com.atheris.compliance.tenant.backend.shared.rbac;

public enum Scope {
    ORGANISATION,
    DEPARTMENT,
    UNIT,
    SELF;

    public static Scope from(String value) {
        if (value == null || value.isBlank()) return ORGANISATION;
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return ORGANISATION;
        }
    }
}
