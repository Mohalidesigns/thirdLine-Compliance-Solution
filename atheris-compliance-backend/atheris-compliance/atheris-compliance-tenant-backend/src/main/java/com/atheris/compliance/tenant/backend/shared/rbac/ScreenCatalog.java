package com.atheris.compliance.tenant.backend.shared.rbac;

import java.util.Arrays;
import java.util.List;

public final class ScreenCatalog {

    private ScreenCatalog() {}

    public static List<Screen> all() {
        return Arrays.asList(Screen.values());
    }

    public static Screen byKey(String key) {
        if (key == null) return null;
        try {
            return Screen.valueOf(key.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
