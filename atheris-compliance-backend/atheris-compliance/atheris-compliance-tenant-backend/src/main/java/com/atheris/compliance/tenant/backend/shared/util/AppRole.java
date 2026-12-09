package com.atheris.compliance.tenant.backend.shared.util;

import com.atheris.compliance.tenant.backend.shared.rbac.Screen;

import java.util.LinkedHashSet;
import java.util.Set;

public final class AppRole {

    private AppRole() {}

    public static final String ANALYST = "ANALYST";
    public static final String CCO = "CCO";
    public static final String TENANT_ADMIN = "TENANT_ADMIN";
    public static final String VIEWER = "VIEWER";
    public static final String DEPARTMENT_VIEW = "DEPARTMENT_VIEW";
    public static final String UNIT_VIEW = "UNIT_VIEW";
    public static final String DEPARTMENT_AUDIT = "DEPARTMENT_AUDIT";
    public static final String UNIT_AUDIT = "UNIT_AUDIT";
    public static final String RETURN_CONTRIBUTOR = "RETURN_CONTRIBUTOR";
    public static final String CONTROL_CONTRIBUTOR = "CONTROL_CONTRIBUTOR";
    public static final String USER_ADMIN = "USER_ADMIN";

    public static final Set<String> BASE_SYSTEM = Set.of(
        ANALYST, CCO, TENANT_ADMIN, VIEWER, DEPARTMENT_VIEW, UNIT_VIEW,
        DEPARTMENT_AUDIT, UNIT_AUDIT, RETURN_CONTRIBUTOR, CONTROL_CONTRIBUTOR, USER_ADMIN);

    public static final Set<String> SYSTEM = buildSystem();

    private static Set<String> buildSystem() {
        Set<String> codes = new LinkedHashSet<>(BASE_SYSTEM);
        for (Screen s : Screen.values()) {
            codes.add(s.name() + "_VIEWER");
            codes.add(s.name() + "_EDITOR");
        }
        return Set.copyOf(codes);
    }

    public static String screenViewer(Screen s) {
        return s.name() + "_VIEWER";
    }

    public static String screenEditor(Screen s) {
        return s.name() + "_EDITOR";
    }

    public static final String USER_MANAGERS =
        "'" + TENANT_ADMIN + "','" + CCO + "','" + USER_ADMIN + "','" + ANALYST + "'";

    public static final String CONTRIBUTORS =
        "'" + ANALYST + "','" + CCO + "','" + TENANT_ADMIN + "','" + RETURN_CONTRIBUTOR
            + "','" + CONTROL_CONTRIBUTOR + "'";

    public static final String REVIEWERS =
        "'" + ANALYST + "','" + CCO + "','" + TENANT_ADMIN + "'";

    public static final java.util.Set<String> READ_ONLY =
        java.util.Set.of(VIEWER, DEPARTMENT_AUDIT, UNIT_AUDIT);

    public static final String WRITE_OBLIGATIONS = "hasAuthority('PERM_WRITE_OBLIGATIONS') or hasAuthority('PERM_ADMIN')";
    public static final String WRITE_CONTROLS = "hasAuthority('PERM_WRITE_CONTROLS') or hasAuthority('PERM_ADMIN')";
    public static final String WRITE_RETURNS = "hasAuthority('PERM_WRITE_RETURNS') or hasAuthority('PERM_ADMIN')";
    public static final String WRITE_FINDINGS = "hasAuthority('PERM_WRITE_FINDINGS') or hasAuthority('PERM_ADMIN')";
    public static final String WRITE_ACTS = "hasAuthority('PERM_WRITE_ACTS') or hasAuthority('PERM_ADMIN')";
    public static final String WRITE_REGULATORS = "hasAuthority('PERM_WRITE_REGULATORS') or hasAuthority('PERM_ADMIN')";
    public static final String WRITE_EVIDENCE = "hasAuthority('PERM_WRITE_EVIDENCE') or hasAuthority('PERM_ADMIN')";
    public static final String WRITE_ASSESSMENTS = "hasAuthority('PERM_WRITE_ASSESSMENTS') or hasAuthority('PERM_ADMIN')";
    public static final String WRITE_REVIEW = "hasAuthority('PERM_WRITE_REVIEW_INBOX') or hasAuthority('PERM_ADMIN')";
    public static final String WRITE_ORGANIZATION = "hasAuthority('PERM_WRITE_ORGANIZATION') or hasAuthority('PERM_ADMIN')";
    public static final String WRITE_SETTINGS = "hasAuthority('PERM_WRITE_SETTINGS') or hasAuthority('PERM_ADMIN')";
}
