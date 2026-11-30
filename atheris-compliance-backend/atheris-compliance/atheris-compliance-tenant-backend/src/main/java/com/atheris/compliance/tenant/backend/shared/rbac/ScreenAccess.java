package com.atheris.compliance.tenant.backend.shared.rbac;

public enum ScreenAccess {
    NONE,
    READ,
    WRITE;

    public boolean canRead() {
        return this != NONE;
    }

    public boolean canWrite() {
        return this == WRITE;
    }

    public static ScreenAccess from(String value) {
        if (value == null || value.isBlank()) return NONE;
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return NONE;
        }
    }
}
